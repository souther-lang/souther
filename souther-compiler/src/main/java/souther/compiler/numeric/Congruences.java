package souther.compiler.numeric;

import java.math.BigInteger;

/**
 * The whole numbers that leave one remainder by one divisor, and what two such classes have in
 * common.
 *
 * <p>Two classes either share a class of their own, modulo the least common multiple of the two
 * divisors, or share nothing: they share nothing exactly where the two residues differ by something
 * the greatest common divisor does not divide. So what several remainders of one place ask for is
 * answered by arithmetic and not by stepping through the product of the divisors, which is as wide as
 * the figure of steps a search is allowed and a walk that ends there has found out nothing.
 */
public record Congruences(BigInteger residue, BigInteger modulus) {

    public Congruences {
        if (modulus.signum() <= 0) {
            throw new IllegalArgumentException("a class is of a divisor above nought: " + modulus);
        }
        residue = residue.mod(modulus);
    }

    /**
     * The numbers {@code x} at which {@code weight·x + constant} leaves nothing by {@code modulus},
     * or null where none does: a class modulo the modulus over what it shares with the weight,
     * where that shared part divides the constant.
     */
    public static Congruences solving(BigInteger weight, BigInteger constant, BigInteger modulus) {
        if (modulus.signum() <= 0) {
            throw new IllegalArgumentException("a class is of a divisor above nought: " + modulus);
        }
        BigInteger shared = weight.gcd(modulus);
        if (constant.mod(shared).signum() != 0) {
            return null;
        }
        BigInteger reduced = modulus.divide(shared);
        if (reduced.equals(BigInteger.ONE)) {
            return new Congruences(BigInteger.ZERO, BigInteger.ONE);
        }
        return new Congruences(constant.divide(shared).negate()
                .multiply(weight.divide(shared).modInverse(reduced)), reduced);
    }

    /** Whether {@code whole} is one of the class. */
    public boolean holds(BigInteger whole) {
        return whole.mod(modulus).equals(residue);
    }

    /** The numbers both classes hold, or null where there are none. */
    public Congruences meet(Congruences other) {
        BigInteger gcd = modulus.gcd(other.modulus);
        BigInteger apart = other.residue.subtract(residue);
        if (apart.mod(gcd).signum() != 0) {
            return null;
        }
        BigInteger reducedOther = other.modulus.divide(gcd);
        BigInteger reducedThis = modulus.divide(gcd);
        BigInteger steps = reducedOther.equals(BigInteger.ONE) ? BigInteger.ZERO
                : apart.divide(gcd).multiply(reducedThis.modInverse(reducedOther))
                        .mod(reducedOther);
        BigInteger lcm = modulus.multiply(reducedOther);
        return new Congruences(residue.add(modulus.multiply(steps)), lcm);
    }

    /** The least number of the class that is at or above {@code floor}. */
    public BigInteger leastAtOrAbove(BigInteger floor) {
        return floor.add(residue.subtract(floor).mod(modulus));
    }

    /** The greatest number of the class that is at or below {@code ceiling}. */
    public BigInteger greatestAtOrBelow(BigInteger ceiling) {
        return ceiling.subtract(ceiling.subtract(residue).mod(modulus));
    }
}
