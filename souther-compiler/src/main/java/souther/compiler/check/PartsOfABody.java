package souther.compiler.check;

import souther.compiler.ast.Hir;
import souther.compiler.check.SaidOrGiven.Said;
import souther.compiler.types.BindingId;
import souther.compiler.types.Type;

import java.util.Objects;
import java.util.Set;

/**
 * The parts one reading of a body came to, for reading again only those that rest on a function that
 * came to take more.
 *
 * <p>The body is a part, and inside it so is what a {@code let} binds and each expression that holds
 * others. What a part {@linkplain Said said} of the functions it uses is held with it, and is
 * replaced by what it says when it is read again. {@link RoundsOverParts} says which are.
 *
 * <p>What is read while the variables of an application are being settled is no part of its own: it
 * may say something of those variables, which are the application's. It is read again with the part
 * that application is. So is a body that is read once and answered to each that asks.
 *
 * <p>Reading a part is opened and closed ({@link Place}) by whoever reads it, and never made in here:
 * a body stands in a body in a body, and a reading made from here would stand on the call stack at
 * each of them.
 */
final class PartsOfABody {

    private final OneTypeForABinding functions;
    private final WrittenOver writtenOver;
    /** Whether the parts of what is read are held at all. */
    private boolean recorded;
    /** The body, or null until it is read. */
    private PartOfABody body;
    /** The part being read, or null outside the body. */
    private PartOfABody within;
    /** What the last {@code let} come to in {@code within} holds under its binding, or null. */
    private Hir.Expr tail;
    /** What is being read says what it does here, or null where no part is being read. */
    private Said now;
    /** Whether what is read now is no part of its own, but of the one it is read in. */
    private boolean whole;
    private int met;
    /** Whether anything but the body was read, or gave a function something. */
    private boolean readOutside;
    /** What reads parts again, or null while the whole body is read. */
    private RoundsOverParts rounds;

    PartsOfABody(OneTypeForABinding functions, WrittenOver writtenOver) {
        this.functions = functions;
        this.writtenOver = writtenOver;
    }

    /** Begins a reading of the whole body, whose parts are held where that is {@code recorded}. */
    void begins(boolean recorded) {
        this.recorded = recorded;
        body = null;
        within = null;
        tail = null;
        now = null;
        whole = false;
        met = 0;
        readOutside = false;
    }

    /** What is read somewhere, from when that is opened until it is closed. */
    final class Place implements AutoCloseable {

        private final PartOfABody withinBefore = within;
        private final Hir.Expr tailBefore = tail;
        private final Said nowBefore = now;
        private final boolean wholeBefore = whole;
        /** The part being read, or null where what is read is of the part it stands in. */
        private final PartOfABody part;
        /** What is said once this is closed, or null. */
        private final Said then;
        /** What it stands as without being read, or null. */
        private final Object standsAs;
        private boolean came;

        private Place(PartOfABody part, Said then, Object standsAs) {
            this.part = part;
            this.then = then;
            this.standsAs = standsAs;
        }

        /** What was read here before, where that is what would be read now, or null where this is to
         *  be read. */
        Object standsAs() {
            return standsAs;
        }

        /** Says what is read here: {@code read}, which is {@code type} to what stands around it. */
        void comesTo(Object read, Object type) {
            came = true;
            if (part != null) {
                part.comesTo(read, type);
            }
        }

        @Override
        public void close() {
            within = withinBefore;
            tail = tailBefore;
            now = nowBefore;
            whole = wholeBefore;
            if (then != null && now != null) {
                says(then);
            }
            if (part != null) {
                closes(part, came);
            }
        }
    }

    /** Whether there is a place to open where {@code e} is read as an expression in {@code env}. */
    boolean standsApart(Hir.Expr e, Scope env) {
        return readsParts(env) && mayStandApart(e);
    }

    /** Whether {@code e} may be a part where it is come to as an expression. The body is, and is
     *  come to outside every part. A lambda is read by what it is handed to, what holds nothing is
     *  read as soon as looked up, and the lets of one body are one expression. */
    private boolean mayStandApart(Hir.Expr e) {
        return within == null || switch (e) {
            case Hir.IntLit _, Hir.DecimalLit _, Hir.StringLit _, Hir.BoolLit _, Hir.Var _,
                 Hir.Unreachable _, Hir.ValueBuild _, Hir.ValueInvocation _, Hir.Block _ -> false;
            case Hir.LetIn _ -> e != tail;
            default -> true;
        };
    }

    /** Opens the reading of {@code e}, which {@linkplain #standsApart stands apart} in {@code env},
     *  where {@code expected} is taken, or answers null where nothing is held of it. {@code again}
     *  reads it once more. */
    Place opens(Hir.Expr e, Scope env, Type expected, PartOfABody.Again again) {
        return opens(e, false, env, expected, again);
    }

    /** The same of what {@code li} binds, whether or not that stands apart. */
    Place opensBinding(Hir.LetIn li, Scope env, PartOfABody.Again again) {
        if (!readsParts(env)) {
            return null;
        }
        tail = li.body();
        return opens(li, true, env, null, again);
    }

    private boolean readsParts(Scope env) {
        return recorded && !whole && env.decisions() == null
                && functions.readsTheWholeForItsUses();
    }

    private Place opens(Hir.Expr at, boolean binding, Scope env, Type expected,
                        PartOfABody.Again again) {
        if (within == null) {
            if (body != null) {
                readOutside = true;
                return null;
            }
            body = new PartOfABody(at, false, null);
            body.begins(env, expected, again);
            return opened(body);
        }
        PartOfABody once = within.insideAt(at);
        if (once != null) {
            // Come to again in one reading of what is around it. Read as it was, all it says is
            // said; read as anything else, it is of what it stands in.
            boolean alike = once.env() == env && Objects.equals(once.expected(), expected);
            return asAWhole(alike ? new Said() : now, null);
        }
        PartOfABody part = rounds == null ? new PartOfABody(at, binding, within)
                : within.beforeAt(at);
        if (part == null || part.gone()) {
            return asAWhole(now, null);
        }
        if (rounds != null && rounds.standsAsItWas(part, env, expected)) {
            inside(part);
            return new Place(null, null, part.read());
        }
        part.begins(env, expected, again);
        if (rounds != null) {
            rounds.reads(part);
        }
        return opened(part);
    }

    private Place opened(PartOfABody part) {
        Place place = new Place(part, null, null);
        within = part;
        tail = null;
        now = part.said();
        return place;
    }

    /** Opens {@code part} once more, as what stands around it had it read. */
    Place opensAgain(PartOfABody part) {
        part.begins(part.env(), part.expected(), part.again());
        return opened(part);
    }

    private Place asAWhole(Said said, Said then) {
        Place place = new Place(null, then, null);
        whole = true;
        now = said;
        return place;
    }

    private void closes(PartOfABody part, boolean came) {
        part.ends();
        if (!came) {
            part.isGone();
            if (now != null) {
                now.restsOn(all(part));
            }
            return;
        }
        if (rounds == null) {
            part.standsAt(met++);
        } else {
            rounds.wasRead(part);
        }
        if (within != null) {
            inside(part);
        }
    }

    /** Says that {@code part} stands in what is being read. Where that is put back it gives nothing,
     *  and what is being read rests on it as on what it read itself. */
    private void inside(PartOfABody part) {
        PartOfABody around = within;
        Said here = now;
        around.holds(part);
        writtenOver.wrote(() -> {
            around.holdsNoMore(part);
            here.restsOn(all(part));
        });
    }

    /** What {@code part} and those inside it said, to be rested on. */
    private static Said all(PartOfABody part) {
        Said all = new Said();
        all.restsOn(part.said());
        part.inside().forEach(each -> all.restsOn(all(each)));
        return all;
    }

    /** Opens the reading of something that says what it does in {@code said}, which is then said
     *  here, or answers null where no part is being read. */
    Place opensInto(Said said) {
        if (now == null) {
            return null;
        }
        Place place = new Place(null, said, null);
        now = said;
        return place;
    }

    /** The same, where what is read is held to be answered to whatever asks for it, and so is of
     *  each of those as a whole. */
    Place opensOneHeld(Said said) {
        return now == null ? null : asAWhole(said, said);
    }

    /** Says that what is being read gives {@code parameter} a value of type {@code given}. */
    void gives(OneTypeForABinding.Parameter parameter, Type given) {
        if (now == null) {
            readOutside = true;
        } else {
            says(new SaidOrGiven.Gave(parameter, given));
        }
    }

    /** Says again what was {@code said}, that being said already in this reading of the body. */
    void again(Said said) {
        if (now != null) {
            says(said);
        }
    }

    private void says(SaidOrGiven entry) {
        Said here = now;
        here.says(entry);
        writtenOver.wrote(here::putsBackTheLast);
    }

    /** Says that what is being read asks what is known of {@code function}. */
    void asks(BindingId function) {
        if (now != null) {
            now.asks(function);
        }
    }

    /** Says that what is being read asks what the body of {@code function} comes to. */
    void asksTheBodyOf(BindingId function) {
        if (now != null) {
            now.asksTheBodyOf(function);
        }
    }

    /** Says that what is being read rests on what was {@code said}, which gives nothing here. */
    void restsOn(Said said) {
        if (now != null) {
            now.restsOn(said);
        }
    }

    /**
     * Settles what the functions take by reading parts again, round after round, {@code moved} being
     * the parameters that took more by the end of the reading of the whole body.
     */
    void settle(Set<OneTypeForABinding.Parameter> moved) {
        if (readOutside || body == null) {
            return;
        }
        rounds = new RoundsOverParts(functions, this, body);
        try {
            rounds.settle(moved);
        } finally {
            rounds = null;
        }
    }
}
