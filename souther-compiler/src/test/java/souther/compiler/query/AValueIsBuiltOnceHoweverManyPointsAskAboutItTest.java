package souther.compiler.query;

import org.junit.jupiter.api.Test;

import souther.compiler.ACompiledModel;
import souther.compiler.ast.Hir;
import souther.compiler.check.BoundaryInput;
import souther.compiler.check.BoundaryOutput;
import souther.compiler.check.RuleReadings;
import souther.compiler.execute.BoundaryValues;
import souther.compiler.generated.GeneratedLinkage.GeneratedClassDefect;
import souther.compiler.observe.ObservedValue;
import souther.compiler.partition.FixtureTemplate;
import souther.compiler.types.FixtureReferenceOrigin;
import souther.compiler.types.LeafScalar;
import souther.compiler.types.ReachName;
import souther.compiler.types.Type;
import souther.compiler.types.TypeReachName;
import souther.compiler.types.ValueName;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * What a value comes to through the decoder is worked out once for the classes it is built against.
 *
 * <p>A search tries one candidate at every point of a border and under every way of standing the
 * dependencies in, and what the decoder makes of the candidate is the same each time — it is asked
 * about the position and the fixture and about nothing the search is doing. Whether the value
 * stands at the point is the other half and is asked of what comes back, at each point; nothing
 * here keeps that.
 */
class AValueIsBuiltOnceHoweverManyPointsAskAboutItTest {

    private static final BoundaryInput INT = new BoundaryInput.Scalar(LeafScalar.INT);

    private static final BoundaryInput TEXT = new BoundaryInput.Scalar(LeafScalar.STRING);

    /** One position and one fixture, asked about again and again: the decoder runs once. */
    @Test
    void theSameValueAtTheSamePositionIsBuiltOnce() {
        Counting source = new Counting(new BoundaryValues.Built.Value(new ObservedValue.Integer(7)));
        FixturesAtTheBoundary remembered = FixturesAtTheBoundary.remembering(source);

        BoundaryValues.Built first = remembered.build(INT, seven());
        for (int again = 0; again < 3; again++) {
            assertSame(first, remembered.build(INT, seven()));
        }
        assertEquals(1, source.asked.size(), "one position, one fixture, one answer");
    }

    /**
     * Two occurrences of one name are one value to ask about.
     *
     * <p>Their trees differ — each carries the reference the run composed — and a row writes the
     * same line for both, which is what the decoder is asked about.
     */
    @Test
    void twoOccurrencesOfOneNameAreBuiltOnce() {
        Counting source = new Counting(new BoundaryValues.Built.Value(new ObservedValue.Integer(7)));
        FixturesAtTheBoundary remembered = FixturesAtTheBoundary.remembering(source);
        ReachName.Own standard = new ReachName.Own(new ValueName.Helper("g", "standard"));
        FixtureTemplate first = FixtureTemplate.named(standard, new FixtureReferenceOrigin(0));
        FixtureTemplate second = FixtureTemplate.named(standard, new FixtureReferenceOrigin(1));
        assertNotEquals(first.value(), second.value(), "two references, composed apart");

        assertSame(remembered.build(INT, first), remembered.build(INT, second));
        assertEquals(1, source.asked.size(), "one line a row writes, one answer");
    }

    /** A refusal is the decoder's answer about the fixture as much as a value is, and is kept. */
    @Test
    void aRefusalIsKeptTheWayAValueIs() {
        Counting source = new Counting(new BoundaryValues.Built.Refused("not this one"));
        FixturesAtTheBoundary remembered = FixturesAtTheBoundary.remembering(source);

        remembered.build(INT, seven());
        remembered.build(INT, seven());

        assertEquals(1, source.asked.size());
    }

    /**
     * And what was thrown is not.
     *
     * <p>A runtime that would not link, or an evaluation that ran out, says something about this run
     * and nothing about the fixture — so the next asking finds out again.
     */
    @Test
    void whatWasThrownIsAskedAgain() {
        Counting source = new Counting(null);
        FixturesAtTheBoundary remembered = FixturesAtTheBoundary.remembering(source);

        assertThrows(LinkageError.class, () -> remembered.build(INT, seven()));
        assertThrows(LinkageError.class, () -> remembered.build(INT, seven()));

        assertEquals(2, source.asked.size());
    }

    /** Another fixture, or the same fixture at another position, is another question. */
    @Test
    void anotherFixtureOrAnotherPositionIsAskedAboutAsItself() {
        Counting source = new Counting(new BoundaryValues.Built.Value(new ObservedValue.Integer(7)));
        FixturesAtTheBoundary remembered = FixturesAtTheBoundary.remembering(source);

        remembered.build(INT, seven());
        remembered.build(INT, FixtureTemplate.integer(8));
        remembered.build(TEXT, seven());

        assertEquals(3, source.asked.size());
    }

    /**
     * What a dependency answers with is kept the same way, by the type answered with and the text,
     * and apart from the same type at an input.
     */
    @Test
    void whatADependencyAnswersWithIsBuiltOnceForEachTypeAndValue() {
        Counting source = new Counting(new BoundaryValues.Built.Refused("not this one"));
        FixturesAtTheBoundary remembered = FixturesAtTheBoundary.remembering(source);
        BoundaryOutput number = new BoundaryOutput.Scalar(LeafScalar.INT);

        BoundaryValues.Built first = remembered.buildAnswer(number, seven());
        assertSame(first, remembered.buildAnswer(number, seven()));
        remembered.buildAnswer(number, FixtureTemplate.integer(8));
        remembered.buildAnswer(new BoundaryOutput.Scalar(LeafScalar.STRING), seven());
        remembered.build(INT, seven());

        assertEquals(4, source.asked.size(), "one answer per type and value");
    }

    /**
     * And the classes a module's values are built against are asked this way.
     *
     * <p>Built again on every asking, the same fixture would come back as a new value each time — an
     * equal one, and the work of the decoder done over.
     */
    @Test
    void theClassesOfAModuleAnswerOnceForEachValue() {
        Compilation compilation = Compilation.ofSource("""
                module g

                data Ok
                data Amount = Int

                let standard = Amount(7)

                behavior read : (x: Int) -> Ok
                behavior charge : (a: Amount) -> Ok
                behavior price : () -> Amount

                data Pair = { a: Int, b: Int }
                behavior add : (p: Pair) -> Ok
                """, "Main");
        ACompiledModel.checks(compilation);
        FixturesAtTheBoundary building = Adequacy.constructing(compilation.db(), "g");
        assertNotNull(building, "the module has classes to build against");

        BoundaryValues.Built built = building.build(INT, seven());
        assertInstanceOf(BoundaryValues.Built.Value.class, built);
        assertSame(built, building.build(INT, seven()));

        BoundaryValues.Built refused = building.build(INT, FixtureTemplate.string("seven"));
        assertInstanceOf(BoundaryValues.Built.Refused.class, refused);
        assertSame(refused, building.build(INT, FixtureTemplate.string("seven")));

        BoundaryInput amount = compilation.signatures("g").get("charge").ins().get(0);
        ReachName.Own standard = new ReachName.Own(new ValueName.Helper("g", "standard"));
        BoundaryValues.Built named = building.build(amount,
                FixtureTemplate.named(standard, new FixtureReferenceOrigin(0)));
        assertInstanceOf(BoundaryValues.Built.Value.class, named,
                "a name the module states is built as what it names");
        assertSame(named, building.build(amount,
                FixtureTemplate.named(standard, new FixtureReferenceOrigin(1))),
                "and another occurrence of the name is the same value to ask about");
        assertInstanceOf(BoundaryValues.Built.Refused.class,
                building.build(compilation.signatures("g").get("add").ins().get(0),
                        FixtureTemplate.named(standard, new FixtureReferenceOrigin(0))),
                "a number where an object is read is a value refused, and not the decoder failing");

        // A name no class holds a value for is not a value refused: it is this compiler
        // disagreeing with itself, and is no answer about the value to be kept.
        FixtureTemplate unmade = FixtureTemplate.named(
                new ReachName.Own(new ValueName.Helper("g", "unmade")), new FixtureReferenceOrigin(0));
        assertThrows(GeneratedClassDefect.class, () -> building.build(amount, unmade));
        assertThrows(GeneratedClassDefect.class, () -> building.buildAnswer(
                compilation.signatures("g").get("price").out(), unmade));
        assertThrows(GeneratedClassDefect.class, () -> building.buildAlone(amount.type(), unmade));
    }

    /**
     * What a value's own type says of it is kept the same way, by the type and the text.
     *
     * <p>A search asks it of every value in an assignment before composing that assignment, the
     * first one included, and the same values stand at the same types in every search of a module.
     */
    @Test
    void whatAValuesOwnTypeSaysIsAskedOnceForEachTypeAndValue() {
        Counting source = new Counting(new BoundaryValues.Built.Refused("not this one"));
        FixturesAtTheBoundary remembered = FixturesAtTheBoundary.remembering(source);

        Optional<BoundaryValues.Built> first = remembered.buildAlone(Type.INT, seven());
        assertSame(first, remembered.buildAlone(Type.INT, seven()));
        remembered.buildAlone(Type.INT, FixtureTemplate.integer(8));
        remembered.buildAlone(Type.STRING, seven());

        assertEquals(3, source.asked.size(), "one answer per type and value");
    }

    /** A building that ran out found nothing out about the value, whichever way it was asked. */
    @Test
    void aBuildingThatRanOutIsAskedAgain() {
        Counting source = new Counting(new BoundaryValues.Built.RanOut());
        FixturesAtTheBoundary remembered = FixturesAtTheBoundary.remembering(source);

        for (int again = 0; again < 2; again++) {
            remembered.build(INT, seven());
            remembered.buildAnswer(new BoundaryOutput.Scalar(LeafScalar.INT), seven());
            remembered.buildAlone(Type.INT, seven());
        }

        assertEquals(6, source.asked.size());
    }

    /**
     * A module's classes say which values a declared type refuses on its own, and say nothing of a
     * type nothing decodes on its own, nor of a value whose building ran out.
     *
     * <p>The second is what keeps an optional field's {@code None} on offer: an optional is decoded
     * by the record holding it, and asked about alone it has no decoder to refuse anything. The
     * third is kept apart because a value refused alone is dropped from every value it could be in.
     */
    @Test
    void theClassesOfAModuleSayWhatADeclaredTypeRefusesOnItsOwn() {
        Compilation compilation = Compilation.ofSource("""
                module g

                data Ok
                data Code = String
                    invariant String.matches("[A-Z]{3}", value)
                data Places = Int
                    invariant Decimal.round(value, HALF_UP, 1.5m) > 0.0m

                behavior read : (c: Code) -> Ok
                behavior round : (p: Places) -> Ok
                """, "Main");
        ACompiledModel.checks(compilation);
        FixturesAtTheBoundary building = Adequacy.constructing(compilation.db(), "g");
        assertNotNull(building, "the module has classes to build against");
        Type.Ref code = assertInstanceOf(Type.Ref.class,
                compilation.signatures("g").get("read").ins().get(0).type());
        TypeReachName.Written written = assertInstanceOf(TypeReachName.Written.class,
                RuleReadings.of(compilation, "g").symbols().scope().reach(code.name()));

        BoundaryValues.Built.Value admitted = assertInstanceOf(BoundaryValues.Built.Value.class,
                building.buildAlone(code, FixtureTemplate.newtype(written,
                        FixtureTemplate.string("ABC"))).orElseThrow());
        assertEquals(new ObservedValue.Text("ABC"), assertInstanceOf(ObservedValue.Constructed.class,
                admitted.observed()).field("value"), "the value it built is the one a row would carry");
        assertInstanceOf(BoundaryValues.Built.Refused.class, building.buildAlone(code,
                FixtureTemplate.newtype(written, FixtureTemplate.string("x"))).orElseThrow());
        assertEquals(Optional.empty(),
                building.buildAlone(Type.option(code),
                        FixtureTemplate.newtype(written, FixtureTemplate.string("x"))));
        assertThrows(IllegalStateException.class,
                () -> building.buildAlone(Type.var("a"), FixtureTemplate.string("x")),
                "a type variable reaching a fixture is this compiler disagreeing with itself,"
                        + " and is not read as a type nothing decodes");

        Type.Ref places = assertInstanceOf(Type.Ref.class,
                compilation.signatures("g").get("round").ins().get(0).type());
        assertEquals(Optional.of(new BoundaryValues.Built.RanOut()), building.buildAlone(places,
                FixtureTemplate.newtype(assertInstanceOf(TypeReachName.Written.class,
                                RuleReadings.of(compilation, "g").symbols().scope()
                                        .reach(places.name())),
                        FixtureTemplate.integer(5_000_000_000L))),
                "a rule that ran out of room refused nothing");
    }

    private static FixtureTemplate seven() {
        return FixtureTemplate.integer(7);
    }

    /** A decoder that says one thing, and writes down every time it was asked; throws where that
     *  one thing is nothing. */
    private static final class Counting implements BoundaryValues {

        private final Built answer;
        private final List<String> asked = new ArrayList<>();

        Counting(Built answer) {
            this.answer = answer;
        }

        @Override
        public Built build(BoundaryInput at, Hir.Expr fixture) {
            return said(at + " " + fixture);
        }

        @Override
        public Built buildAnswer(BoundaryOutput answered, Hir.Expr fixture) {
            return said("answered " + answered + " " + fixture);
        }

        private Built said(String of) {
            asked.add(of);
            if (answer == null) {
                throw new LinkageError("no runtime");
            }
            return answer;
        }

        @Override
        public Optional<Built> buildAlone(Type type, Hir.Expr fixture) {
            return Optional.of(said(Type.show(type) + " " + fixture));
        }
    }
}
