package souther.compiler.inputs;

import souther.compiler.core.Core;

import java.util.Objects;

/**
 * A closure: the block it is, and what that is read in where it was written.
 *
 * <p>What applies a closure may stand elsewhere than where it was written, and its body reads the
 * names it was written under. So a reader going into it goes in from {@code at}, on the application
 * the operation applying it makes ({@link InputReads#insideTheClosure}).
 */
public record Closure(Core.Block block, InputReads at) {

    public Closure {
        Objects.requireNonNull(block, "a closure is some block");
        Objects.requireNonNull(at, "and is written somewhere");
    }
}
