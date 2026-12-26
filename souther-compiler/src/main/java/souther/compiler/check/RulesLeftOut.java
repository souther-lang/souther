package souther.compiler.check;

import souther.compiler.types.TypeSymbol;

import java.util.Set;

/**
 * Which rules a reading was asked to leave out.
 *
 * <p>A reading is asked to leave a declaration's rules out so that the end which moves says which
 * declaration was holding it. What is left out is a property of each rule — the declaration that
 * wrote it — and not of the value the reading happens to be opened at. The two are the same name
 * only where a declaration writes its own clauses and spreads nothing: a rule a spread carries in
 * was written where it was written, and a sum states what its cases share while writing none of it.
 *
 * @param declarations which declarations' rules are left out
 */
record RulesLeftOut(Set<TypeSymbol> declarations) {

    /** Every rule is read. */
    static final RulesLeftOut NONE = new RulesLeftOut(Set.of());

    /** Whether this reading was asked to leave {@code rule} out. Asked of the rule, which carries
     *  the declaration it was written on however far it has travelled. */
    boolean excludes(RuleRef.Invariant rule) {
        return declarations.contains(rule.clause().id().declaredOn());
    }
}
