package souther.compiler.partition;

import souther.compiler.core.Core;
import souther.compiler.inputs.CasesLeft;
import souther.compiler.inputs.DeclaredInput;
import souther.compiler.inputs.InputReading;
import souther.compiler.inputs.InputReads;
import souther.compiler.inputs.ReadingQuestion;
import souther.compiler.inputs.Refinement;
import souther.compiler.inputs.TermPath;
import souther.compiler.meaning.DecisionSubject;
import souther.compiler.meaning.Proposition;

import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * The question a fork on a computed value asks of the input, and what each arm answers.
 *
 * @param of       the position the arms divide
 * @param question what the arms leave it, which is the answers of the one question
 * @param answered which of those the arm at an index leaves it. An arm the declarations already
 *                 decide asks nothing and has no entry
 */
record DividedInput(DecisionSubject.AnInput of, Set<CasesLeft> question,
                    Map<Integer, CasesLeft> answered) {

    /** Kept for the whole reading, so held as the one meaning of the fork it is. The order is
     *  the arms', which a copy through {@code Set.copyOf} would not keep. */
    DividedInput {
        question = Collections.unmodifiableSet(new LinkedHashSet<>(question));
        answered = Collections.unmodifiableMap(new LinkedHashMap<>(answered));
    }

    /**
     * The position of the input the arms of {@code fork} divide between them, where every arm
     * states a case of that one position and no two leave it a case in common; empty where an arm
     * states anything else, because nothing then says the arms divide it. What each leaves the
     * position is what the declarations leave it
     * ({@link ReachingCuts#taking(TermPath, CasesLeft, InputReading)}), as for a fork on the
     * position itself.
     *
     * <p>A fact of the whole fork, so asked of it and not of each arm.
     */
    static Optional<DividedInput> by(Core.Match fork, InputReads reads, InputReading read) {
        return read.settled(DividedBy.ASKED,
                new DividedBy(new NodeRead(fork, reads), fork.cases().size()));
    }

    /** What the {@code arms} arms of the fork at {@code at} divide. */
    private record DividedBy(NodeRead at, int arms) {

        static final ReadingQuestion<DividedBy, Optional<DividedInput>> ASKED =
                new ReadingQuestion<>(DividedBy::workedOut);

        private Optional<DividedInput> workedOut(InputReading.Answering by) {
            return divided(at.node(), arms, at.reads(), by.read());
        }
    }

    private static Optional<DividedInput> divided(Core fork, int arms, InputReads reads,
                                                  InputReading read) {
        DecisionSubject.AnInput subject = null;
        Map<Integer, CasesLeft> answered = new LinkedHashMap<>();
        Set<Refinement> covered = new HashSet<>();
        for (int part = 0; part < arms; part++) {
            CaseOfAnInput stated = caseOfAnInput(
                    Pullback.ofTheArm(fork, part, reads, read).proposition());
            if (isNoCaseOf(subject, stated)) {
                return Optional.empty();
            }
            subject = stated.of();
            CasesLeft answer = switch (ReachingCuts.taking(subject.at(), stated.cases(), read)) {
                case DeclaredInput.Taking.Narrows(TermPath to) -> to.narrowing();
                case DeclaredInput.Taking.Excluded _ -> stated.cases();
                case DeclaredInput.Taking.Implied _ -> null;
            };
            if (answer != null) {
                for (Refinement atom : answer.atoms()) {
                    if (!covered.add(atom)) {
                        return Optional.empty();
                    }
                }
                answered.put(part, answer);
            }
        }
        return subject == null ? Optional.empty()
                : Optional.of(new DividedInput(subject,
                        new LinkedHashSet<>(answered.values()), answered));
    }

    /** Some cases of one input position, which is what an arm of a fork states of the input when
     *  it states nothing else. */
    private record CaseOfAnInput(DecisionSubject.AnInput of, CasesLeft cases) { }

    /**
     * The cases of one input position {@code stated} says the input is one of, or null where it
     * says anything else.
     *
     * <p>What a body that makes several cases one states is those cases held alternatively, and
     * what its last arm states is its own case held with every earlier arm's denied. Both are
     * cases of the one position, taken as the sets of distinctions they are: an alternative is
     * their union, a conjunction the cases it holds in common less the ones it denies. A denial
     * alone leaves a value every other case and is read as nothing, as is a statement about
     * another position or of another kind.
     */
    private static CaseOfAnInput caseOfAnInput(Proposition stated) {
        return switch (stated) {
            case Proposition.InCases(DecisionSubject.AnInput of, CasesLeft cases, boolean holds, _)
                    when holds -> new CaseOfAnInput(of, cases);
            case Proposition.Any(List<Proposition> parts, _, _) -> {
                DecisionSubject.AnInput of = null;
                Set<Refinement> atoms = new LinkedHashSet<>();
                for (Proposition part : parts) {
                    CaseOfAnInput one = caseOfAnInput(part);
                    if (isNoCaseOf(of, one)) {
                        yield null;
                    }
                    of = one.of();
                    atoms.addAll(one.cases().atoms());
                }
                yield casesOf(of, atoms);
            }
            case Proposition.All(List<Proposition> parts, _, _) -> {
                DecisionSubject.AnInput of = null;
                Set<Refinement> atoms = null;
                Set<Refinement> denied = new HashSet<>();
                for (Proposition part : parts) {
                    if (part instanceof Proposition.InCases(DecisionSubject.AnInput at,
                            CasesLeft cases, boolean holds, _) && !holds) {
                        if (of != null && !of.equals(at)) {
                            yield null;
                        }
                        of = at;
                        denied.addAll(cases.atoms());
                        continue;
                    }
                    CaseOfAnInput one = caseOfAnInput(part);
                    if (isNoCaseOf(of, one)) {
                        yield null;
                    }
                    of = one.of();
                    if (atoms == null) {
                        atoms = new LinkedHashSet<>(one.cases().atoms());
                    } else {
                        atoms.retainAll(one.cases().atoms());
                    }
                }
                if (atoms == null) {
                    yield null;
                }
                atoms.removeAll(denied);
                yield casesOf(of, atoms);
            }
            default -> null;
        };
    }

    /** Whether {@code one} is nothing said of the position {@code of} names, where it names one. */
    private static boolean isNoCaseOf(DecisionSubject.AnInput of, CaseOfAnInput one) {
        return one == null || (of != null && !of.equals(one.of()));
    }

    private static CaseOfAnInput casesOf(DecisionSubject.AnInput of, Set<Refinement> atoms) {
        CasesLeft cases = CasesLeft.ofEach(List.copyOf(atoms));
        return (of == null || cases == null) ? null : new CaseOfAnInput(of, cases);
    }
}
