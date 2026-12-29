package souther.compiler.check;

/**
 * What the modules one module imports publish to it, for a reader to ask for closed under the policy
 * it expands in.
 *
 * <p>The reader names the policy because it is the reader's own: which closing a table takes is
 * decided by what the table expands under ({@link ClosedImports}), and a caller handing over a
 * closing would be deciding it from outside. One stage may hold two readers that expand differently.
 *
 * <p>Asked, and not handed over, because what a module publishes is worth reading only where
 * something here names it. A reader that asks for nothing is not read again when a published body is
 * edited.
 */
@FunctionalInterface
public interface PublishedImports {

    ClosedImports closedUnder(InliningPolicy policy);
}
