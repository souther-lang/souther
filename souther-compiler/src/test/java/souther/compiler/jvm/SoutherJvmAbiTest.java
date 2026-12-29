package souther.compiler.jvm;

import org.junit.jupiter.api.Test;
import souther.compiler.types.TypeKey;
import souther.compiler.types.TypeSymbols;
import souther.compiler.types.TypeSymbol;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * What every class this compiler invents is called. The one place a generated class's name is written
 * out, and the only test that may.
 *
 * <p>Everything else — the compiler, and the tests that load what it emitted — asks
 * {@link SoutherJvmAbi}. That leaves nothing holding the ABI to its spellings, which is what this is
 * for: the names below are the specification, written independently of the mapping that produces
 * them, so a change to either shows up as a disagreement here. Spelled out at every reader instead,
 * one deliberate change to a name arrives as a few hundred failures, none of which says what changed.
 *
 * <p>Every branch of the mapping has a row, so a spelling cannot be changed without a row saying so.
 */
class SoutherJvmAbiTest {

    private static final TypeSymbol.AtModule ORDER = TypeSymbols.declared(new TypeKey("shop", "Order"));

    /** The specification, as a table: an identity and what it is called. */
    private static List<Object[]> abi() {
        List<Object[]> rows = new ArrayList<>();
        GeneratedClass.Value order = new GeneratedClass.Value(ORDER);

        // A declared type is its own name, in the module that declares it.
        rows.add(new Object[] {order, "shop.Order"});

        // A module's behaviors are members of one class of its package, which no declaration can
        // be named as.
        rows.add(new Object[] {new GeneratedClass.Behaviors("shop"), "shop.$Behavior"});

        // A behavior's first letter is capitalized; the behavior's own name is not. What is
        // generated for a behavior has the behavior's class before its own name.
        rows.add(new Object[] {new GeneratedClass.BehaviorInterface("shop", "findOrder"),
                "shop.$Behavior$FindOrder"});
        rows.add(new Object[] {new GeneratedClass.BehaviorImpl("shop", "findOrder"),
                "shop.$Behavior$FindOrder$Impl"});
        rows.add(new Object[] {new GeneratedClass.BehaviorResult("shop", "findOrder"),
                "shop.$Behavior$FindOrder$Result"});

        // A name with no upper-case form is emitted as it was written.
        rows.add(new Object[] {new GeneratedClass.BehaviorImpl("在庫", "引き当てる"),
                "在庫.$Behavior$引き当てる$Impl"});

        // The upper-case form is Unicode 18.0.0's simple mapping and not the running JDK's.
        // U+0277 has had no upper case until 18.0.0 gave it U+A7DD, which no JDK of an earlier
        // Unicode knows.
        rows.add(new Object[] {new GeneratedClass.BehaviorInterface("shop", "ɷrder"),
                "shop.$Behavior$꟝rder"});
        // The whole first character, past the basic plane too: U+10428 maps to U+10400, which
        // neither half of its pair does on its own.
        rows.add(new Object[] {new GeneratedClass.BehaviorInterface("shop",
                new String(Character.toChars(0x10428)) + "rder"),
                "shop.$Behavior$" + new String(Character.toChars(0x10400)) + "rder"});
        // And one letter, never the several a full mapping gives: ß has no simple upper case.
        rows.add(new Object[] {new GeneratedClass.BehaviorInterface("shop", "ße"),
                "shop.$Behavior$ße"});

        // A bridge case belongs to the module that emits it, not to the member's own module, and
        // is named after the whole of what its member is: the kind of type, the module that
        // declares it where one does, and its name.
        rows.add(new Object[] {new GeneratedClass.BridgeCase("ship", TypeSymbols.declared(new TypeKey("inv", "Shortage"))),
                "ship.$Case$Declared$inv$Shortage"});
        rows.add(new Object[] {new GeneratedClass.BridgeCase("ship", TypeSymbols.declared(new TypeKey("a.b", "Shortage"))),
                "ship.$Case$Declared$a$b$Shortage"});
        rows.add(new Object[] {new GeneratedClass.BridgeCase("m", TypeSymbol.primitive("Int")),
                "m.$Case$Primitive$Int"});

        // A codec sits beside what it encodes, whatever that is — a declared type or a union the
        // compiler generated.
        rows.add(new Object[] {new GeneratedClass.Encoder(order), "shop.Order$Enc"});
        rows.add(new Object[] {new GeneratedClass.Decoder(order, DecoderKind.VALUE), "shop.Order$Dec"});
        rows.add(new Object[] {new GeneratedClass.Decoder(order, DecoderKind.JSON), "shop.Order$DecJson"});
        rows.add(new Object[] {new GeneratedClass.Decoder(order, DecoderKind.RECORD), "shop.Order$DecRecord"});
        rows.add(new Object[] {new GeneratedClass.Encoder(
                new GeneratedClass.BehaviorResult("shop", "findOrder")),
                "shop.$Behavior$FindOrder$Result$Enc"});

        // Where the codecs of either are asked: a member type, as Java writes `Order.$Codec`.
        rows.add(new Object[] {new GeneratedClass.Codec(order), "shop.Order$$Codec"});
        rows.add(new Object[] {new GeneratedClass.Codec(
                new GeneratedClass.BehaviorResult("shop", "findOrder")),
                "shop.$Behavior$FindOrder$Result$$Codec"});

        // A word Java keeps is written with `$` after it, by the place it stands in: `record`
        // names a package and not a class.
        rows.add(new Object[] {new GeneratedClass.Value(
                TypeSymbols.declared(new TypeKey("shop.new.record", "record"))),
                "shop.new$.record.record$"});
        rows.add(new Object[] {new GeneratedClass.Helpers("shop.new"), "shop.new$.$Fns"});

        rows.add(new Object[] {new GeneratedClass.Ctfe(order), "shop.Order$Ctfe"});
        rows.add(new Object[] {new GeneratedClass.BehaviorStandIn(
                new GeneratedClass.BehaviorInterface("shop", "findOrder")),
                "shop.$Behavior$FindOrder$Fake"});
        rows.add(new Object[] {new GeneratedClass.Ensures(
                new GeneratedClass.BehaviorInterface("shop", "findOrder")),
                "shop.$Behavior$FindOrder$Ensures"});

        // What belongs to a module rather than to anything in it.
        rows.add(new Object[] {new GeneratedClass.ModuleDeclarations("shop"), "shop.$Module"});
        rows.add(new Object[] {new GeneratedClass.Helpers("shop"), "shop.$Fns"});
        rows.add(new Object[] {new GeneratedClass.RowMethods("shop"), "shop.$Rows"});
        rows.add(new Object[] {new GeneratedClass.Values("shop"), "shop.$Values"});
        rows.add(new Object[] {new GeneratedClass.Lambda("shop", 0), "shop.$Fn0"});
        rows.add(new Object[] {new GeneratedClass.Lambda("shop", 7), "shop.$Fn7"});
        return rows;
    }

    @Test
    void everyGeneratedClassIsCalledWhatTheAbiSaysItIs() {
        for (Object[] row : abi()) {
            GeneratedClass generated = (GeneratedClass) row[0];
            assertEquals(row[1], SoutherJvmAbi.nameOf(generated).binaryName(), generated.toString());
        }
    }

    /** Every kind has at least one row. A kind added without one would be a spelling nothing here
     *  states, which is the state this test exists to make impossible. */
    @Test
    void andEveryKindOfGeneratedClassHasARow() {
        List<Class<?>> stated = new ArrayList<>();
        for (Object[] row : abi()) {
            Class<?> kind = row[0].getClass();
            if (!stated.contains(kind)) {
                stated.add(kind);
            }
        }
        List<Class<?>> kinds = NoPublicWayToMakeAGeneratedClassNameTest.kindsOf(GeneratedClass.class);
        List<Class<?>> missing = new ArrayList<>(kinds);
        missing.removeAll(stated);
        assertEquals(List.of(), missing, "a kind of generated class with no name written down");
        assertEquals(kinds.size(), stated.size());
    }

    /** Where a class of a given name is written, which is the JVM's rule and is stated here for the
     *  same reason the rest is: four readers wanted it and each wrote it out. */
    @Test
    void andAClassOfThatNameIsWrittenWhereTheAbiSaysItIs() {
        assertEquals("shop/Order.class", JvmClassName.classFile("shop.Order"));
        assertEquals("shop/$Behavior$FindOrder$Impl.class",
                SoutherJvmAbi.nameOf(new GeneratedClass.BehaviorImpl("shop", "findOrder")).classFile());
        assertEquals("在庫/$Behavior$引き当てる$Impl.class",
                SoutherJvmAbi.nameOf(new GeneratedClass.BehaviorImpl("在庫", "引き当てる")).classFile());
        assertEquals("Loose.class", JvmClassName.classFile("Loose"));
    }

    /**
     * The one naming rule that runs backwards, and the half of the question it answers.
     *
     * <p>A value class is its type, so the two directions are one rule and it is written once. What
     * comes back is the address whose value class <em>would</em> be spelled that way — nothing more,
     * and an address rather than an identity for that reason. Whether such a type is declared is a
     * declaration world's answer, and so is what was really emitted under the name:
     * {@code shop.FindOrder$Impl} is not a declaration any source could write, and {@code souther.Int}
     * is a primitive, which reaches codegen as a boxed class and never as a value class of its own.
     * Both read back here all the same, because reading back is all this does.
     */
    @Test
    void andAValueClassNameSaysWhichTypeItWouldBe() {
        for (TypeSymbol.AtModule type : List.of(ORDER, TypeSymbols.declared(new TypeKey("在庫", "金額")),
                TypeSymbols.declared(new TypeKey("a.b.c", "Deep")))) {
            assertEquals(type.key(), SoutherJvmAbi.valueTypeCandidate(
                    SoutherJvmAbi.nameOf(new GeneratedClass.Value(type)).binaryName()));
        }
        // A primitive is carried as its boxed class and is a value class of nothing here, so there
        // is no name to ask for rather than a name that reads back.
        assertThrows(IllegalStateException.class,
                () -> SoutherJvmAbi.nameOf(new GeneratedClass.Value(TypeSymbol.primitive("Int"))));
        assertEquals(new TypeKey("shop", "FindOrder$Impl"),
                SoutherJvmAbi.valueTypeCandidate("shop.FindOrder$Impl"),
                "an address for the name, and no claim about what is under it");
        assertEquals(null, SoutherJvmAbi.valueTypeCandidate("Loose"), "a name with no module names no type");
        assertEquals(null, SoutherJvmAbi.valueTypeCandidate(".Foo"));
        assertEquals(null, SoutherJvmAbi.valueTypeCandidate("demo."));
    }

    /**
     * A name the ABI makes up and a name it writes for the source's are never one name. What it
     * makes up holds a {@code $}; what it writes for a type, a field or a part of a module's name
     * is that name, or that name with one {@code $} after it where the target keeps the word.
     * Each is a function of the one name and the place it stands in, so what else is declared
     * changes none of them.
     */
    @Test
    void whatIsMadeUpAndWhatIsTheSourcesAreNeverOneName() {
        for (Object[] row : abi()) {
            GeneratedClass generated = (GeneratedClass) row[0];
            String binary = SoutherJvmAbi.nameOf(generated).binaryName();
            // A `$` before the last character: the one after a word the target keeps is the last.
            String simple = binary.substring(binary.lastIndexOf('.') + 1);
            assertEquals(!(generated instanceof GeneratedClass.Value),
                    simple.substring(0, simple.length() - 1).contains("$"), binary);
        }
        for (String name : List.of("Order", "apply", "hashCode", "class", "record", "int", "金額")) {
            for (String written : List.of(SoutherJvmAbi.typeName(name),
                    SoutherJvmAbi.fieldName(name), SoutherJvmAbi.packageOf(name))) {
                assertTrue(written.equals(name) || written.equals(name + "$"), written);
            }
        }
    }

    /**
     * What is generated to be done to a type is named for what it does and for the type's whole
     * identity, and not for the type's name alone: two types of one name in two modules are two
     * names, and neither is a name the source or Java has. The identity is spelled one way, the
     * way a bridge case spells its member, from the names the model writes.
     */
    @Test
    void anOperationOnATypeIsNamedFromTheTypesWholeIdentity() {
        assertEquals("$construct$Declared$shop$Order", SoutherJvmAbi.factoryOf(ORDER));
        assertEquals("$construct$Declared$a$b$c$Order", SoutherJvmAbi.factoryOf(
                TypeSymbols.declared(new TypeKey("a.b.c", "Order"))));
        assertEquals("$construct$Declared$shop$new$record", SoutherJvmAbi.factoryOf(
                TypeSymbols.declared(new TypeKey("shop.new", "record"))),
                "the identity is the model's and is not the class's name, which Java's words change");
        assertEquals("till.$Case$Declared$shop$Order",
                SoutherJvmAbi.nameOf(new GeneratedClass.BridgeCase("till", ORDER)).binaryName());
    }

    /** And every decoder does, which is the one branch that is a value rather than a kind. */
    @Test
    void andEveryDecoderHasARow() {
        List<DecoderKind> stated = new ArrayList<>();
        for (Object[] row : abi()) {
            if (row[0] instanceof GeneratedClass.Decoder d && !stated.contains(d.kind())) {
                stated.add(d.kind());
            }
        }
        assertEquals(List.of(DecoderKind.values()).size(), stated.size(),
                "a decoder kind with no name written down: " + stated);
    }
}
