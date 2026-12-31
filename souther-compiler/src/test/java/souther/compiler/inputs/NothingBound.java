package souther.compiler.inputs;

import souther.compiler.check.ElementBindings;

import java.util.Map;

/** Where a test that binds names begins: no name bound yet, in a body nothing is known of. */
final class NothingBound {

    private NothingBound() {}

    static BindingEnvironment yet() {
        return new BindingEnvironment(Map.of(), new BodyRead(ElementBindings.NONE,
                ValueDefinitions.NONE, false, DeclaredInput.NONE,
                souther.compiler.carrier.Membership.none()));
    }
}
