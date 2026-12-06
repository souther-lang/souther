package souther.compiler.jvm;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * What one compilation is told of the names of its modules is what the rules say of the packages
 * they are written in, read off the names with no index. The modules are every one, two and
 * three of names of one or two parts, over a word in two cases and a word Java keeps in two
 * cases, in every order.
 */
class JvmClassNamesTest {

    private static final List<String> MODULES = modules();

    private static List<String> modules() {
        List<String> parts = List.of("shop", "Shop", "int", "INT");
        List<String> modules = new ArrayList<>(parts);
        for (String outer : parts) {
            for (String inner : parts) {
                modules.add(outer + "." + inner);
            }
        }
        return modules;
    }

    /** The packages {@code module} is written in and under, from the outermost in. */
    private static List<String> packagesOnTheWayTo(String module) {
        String written = SoutherJvmAbi.packageOf(module);
        List<String> way = new ArrayList<>();
        for (int at = written.indexOf('.'); at >= 0; at = written.indexOf('.', at + 1)) {
            way.add(written.substring(0, at));
        }
        way.add(written);
        return way;
    }

    /**
     * A module is apart only in case from one before it where a package on its way and one on
     * the other's differ in case alone, and it is the later of the two that is told so.
     */
    @Test
    void theLaterOfTwoModulesWrittenUnderNamesApartOnlyInCaseIsTheOneTold() {
        for (String first : MODULES) {
            for (String second : MODULES) {
                for (String third : MODULES) {
                    List<String> held = List.of(first, second, third);
                    Map<String, Boolean> told = new LinkedHashMap<>();
                    for (int i = 0; i < held.size(); i++) {
                        boolean apart = false;
                        for (int j = 0; j < i; j++) {
                            for (String mine : packagesOnTheWayTo(held.get(i))) {
                                for (String other : packagesOnTheWayTo(held.get(j))) {
                                    apart |= !mine.equals(other) && mine.equalsIgnoreCase(other);
                                }
                            }
                        }
                        told.merge(held.get(i), apart, Boolean::logicalOr);
                    }
                    told.values().removeIf(apart -> !apart);

                    assertEquals(told.keySet(),
                            JvmClassNames.modulesApartOnlyInCase(held).keySet(),
                            () -> String.valueOf(held));
                }
            }
        }
    }

    /**
     * A name is a package where a module is written in it or under it, and is said to be made
     * by a module that is: its own where it is the package of one.
     */
    @Test
    void aNameIsAPackageWhereAModuleIsWrittenInItOrUnderIt() {
        for (String first : MODULES) {
            for (String second : MODULES) {
                List<String> held = List.of(first, second);
                Map<String, String> made = new TreeMap<>(JvmClassNames.packagesOf(held));

                Map<String, String> expected = new TreeMap<>();
                for (String module : held) {
                    for (String on : packagesOnTheWayTo(module)) {
                        expected.putIfAbsent(on, null);
                    }
                }
                assertEquals(expected.keySet(), made.keySet(), () -> String.valueOf(held));
                for (Map.Entry<String, String> each : made.entrySet()) {
                    String by = SoutherJvmAbi.moduleIn(each.getValue());
                    assertEquals(true, held.contains(by)
                            && packagesOnTheWayTo(by).contains(each.getKey()),
                            () -> each + " among " + held);
                    if (held.stream().map(SoutherJvmAbi::packageOf)
                            .anyMatch(each.getKey()::equals)) {
                        assertEquals(each.getKey(), each.getValue());
                    }
                }
            }
        }
    }
}
