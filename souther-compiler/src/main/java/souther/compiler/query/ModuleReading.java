package souther.compiler.query;

import souther.compiler.ast.DefinitionRole;

/**
 * Which module of one name a question is about: the module, or the module with what is written for
 * its rows beside it.
 *
 * <p>A module is the same module with its rows and without (spec §example-placement), so a name
 * alone is the module without them, and every question keyed by a name reads that. The rows, the
 * fakes and what an attached file declares are read over it, by the same questions asked of the
 * wider module, and only what runs the rows or says something of them asks. So nothing written for
 * the rows, right or wrong, is behind what a module offers another one: the model is not cut out of
 * an answer about both, which would be there only where both came out.
 */
public enum ModuleReading {

    /** The module: its declarations, its behaviors and its own definitions. */
    THE_MODEL,

    /** The module, its rows and fakes, and what the files attached to it declare for those. */
    WITH_ITS_ROWS;

    /** The narrower of the two that holds a definition made as {@code role}. */
    static ModuleReading holding(DefinitionRole role) {
        return role.isTheModels() ? THE_MODEL : WITH_ITS_ROWS;
    }
}
