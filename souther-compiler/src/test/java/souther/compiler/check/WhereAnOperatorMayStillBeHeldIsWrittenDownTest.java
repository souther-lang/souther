package souther.compiler.check;

import org.junit.jupiter.api.Test;
import souther.compiler.WhatWasCompiled;

import java.lang.classfile.ClassModel;
import java.lang.classfile.CodeElement;
import java.lang.classfile.FieldModel;
import java.lang.classfile.MethodModel;
import java.lang.classfile.Instruction;
import java.lang.classfile.constantpool.PoolEntry;
import java.lang.classfile.constantpool.Utf8Entry;
import java.lang.classfile.instruction.ArrayLoadInstruction;
import java.lang.classfile.instruction.ArrayStoreInstruction;
import java.lang.classfile.instruction.BranchInstruction;
import java.lang.classfile.instruction.ConstantInstruction;
import java.lang.classfile.instruction.ConvertInstruction;
import java.lang.classfile.instruction.DiscontinuedInstruction;
import java.lang.classfile.instruction.IncrementInstruction;
import java.lang.classfile.instruction.LoadInstruction;
import java.lang.classfile.instruction.LookupSwitchInstruction;
import java.lang.classfile.instruction.MonitorInstruction;
import java.lang.classfile.instruction.NewMultiArrayInstruction;
import java.lang.classfile.instruction.NewPrimitiveArrayInstruction;
import java.lang.classfile.instruction.NopInstruction;
import java.lang.classfile.instruction.OperatorInstruction;
import java.lang.classfile.instruction.ReturnInstruction;
import java.lang.classfile.instruction.StackInstruction;
import java.lang.classfile.instruction.StoreInstruction;
import java.lang.classfile.instruction.TableSwitchInstruction;
import java.lang.classfile.instruction.ThrowInstruction;
import java.lang.classfile.instruction.FieldInstruction;
import java.lang.classfile.instruction.InvokeDynamicInstruction;
import java.lang.classfile.instruction.InvokeInstruction;
import java.lang.classfile.instruction.NewObjectInstruction;
import java.lang.classfile.instruction.NewReferenceArrayInstruction;
import java.lang.classfile.instruction.TypeCheckInstruction;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Everywhere an operator can be, and what each of them wants one for.
 *
 * <p>Beside {@link AnOperatorIsAskedWhatItPlacesInOnePlaceTest}, which says how often an operator
 * may be read for what it places. That one holds the crossing from how a comparison is written to
 * what it means to one call; this one is the ground it stands on, so that an operator reaching
 * somewhere new is a line that has to be written down and given a reason. There is no crossing back:
 * what a comparison places is taken from a relation without an operator in between
 * ({@link ComparisonClaim#stating}), so a relation never becomes one.
 *
 * <p><b>And no line here is one a reader has because it holds a comparison.</b> Every reader below
 * a recognition once had the node it was recognised from, which is one call from the operator, and
 * what kept it out of this list was that nobody had made that call yet — a fact about the code and
 * not about the type. {@link souther.compiler.check.Comparison} holds no node now: what it carries
 * is what the operator placed and the two sides it placed it on, and which comparison a reader is
 * talking about is a name of its own. So a line arriving here for that reason is a reader that has
 * gone back to the tree, and that is what it would have to say.
 *
 * <p><b>One list, and the rule it comes from is the machine's.</b> A method that has an operator
 * names the type: to use a value as one, the type has to be established, and a symbolic reference
 * is how that is written down. Which instructions can carry one is a closed set the class file
 * format decides, and {@link #namesTheOperator} is held to that set by javac rather than by
 * anybody's memory of it. So what is here is every method whose code names the operator, together
 * with every method whose signature does and every field of that type — not a list of the ways
 * somebody thought of.
 *
 * <p><b>And nothing here works out what was done with it.</b> A switch, a constant compared
 * against, a set asked for membership and a map asked for an answer are four spellings of one act,
 * and a check that knew three of them would be a check somebody could write the fourth past. So
 * what is fixed is the having, and what each holder does with it is the reason written beside it.
 *
 * <p>Which puts the copiers in the list. A pass that rebuilds a tree meets every operator it walks
 * over and writes each one into the node it is making, and there is nothing to say about that
 * beyond saying it — a line reading "copies it into the node it is rebuilding" is a line anyone who
 * made it do more would have to edit.
 *
 * <p><b>What it does not see, said rather than left to be found.</b> An operator reached by name
 * through reflection is a string, and a string is not a reference to the type. And what is read is
 * this module's classes, so a reader of an operator compiled elsewhere is not here. Both are things
 * to be told about rather than things this can be widened to cover.
 *
 * <p><b>A list and not a count.</b> A number stays right while one line goes and another arrives,
 * and the arriving one is exactly what this is for.
 */
class WhereAnOperatorMayStillBeHeldIsWrittenDownTest {

    private static final String BIN_OP = "Lsouther/compiler/types/BinOp;";

    private static final String OPERATOR = "souther/compiler/types/BinOp";

    /** Something that has an operator, and what it has one for. */
    private record Held(String what, String why) { }

    /**
     * What is handed an operator: a field it is stored in, and a method a caller passes one to.
     *
     * <p>Written {@code owner#field} and {@code owner.method}.
     */
    private static final List<Held> HANDED_IN = List.of(
            new Held("souther.compiler.check.ComputedNumber.Expr.Operated#operator",
                    "the arithmetic a clause writes a number with, as it is evaluated over the"
                            + " ranges or the numbers its places are at"),
            new Held("souther.compiler.check.ComputedNumber.Expr.Operated.<init>",
                    "makes the arithmetic a clause writes a number with"),
            new Held("souther.compiler.ast.Hir.Binary#op",
                    "the resolved tree, which is where an operator is written down"),
            new Held("souther.compiler.core.Core.Binary#op",
                    "the tree a check produces, which carries what the source wrote"),
            new Held("souther.compiler.proof.LibraryTerm.Operator#op",
                    "a library operation's body as the rules reading what it keeps read it, which"
                            + " carries the operators its source wrote"),
            new Held("souther.compiler.proof.Value.Arithmetic#op",
                    "a number a library operation's body computes as a proof reads it, which is"
                            + " the operator its source wrote over the values it read"),
            new Held("souther.compiler.coverage.Settled.Operator#op",
                    "what a comparison of a body compares by, as part of saying what that body"
                            + " does: two bodies alike but for an operator do different things, so"
                            + " a numbering of one is not a numbering of the other. Copied out of"
                            + " the tree rather than read for anything — nothing here asks what the"
                            + " operator means, only whether two of them are the same"),

            new Held("souther.compiler.check.ComparisonPlacement.of",
                    "the one reading of an operator for what it places"),
            new Held("souther.compiler.semantics.ConditionJoin.of",
                    "the one reading of an operator for what a connective composes"),
            new Held("souther.compiler.semantics.ConditionJoin.operator",
                    "the operator that composes a way, asked of the same table and so named nowhere"),

            new Held("souther.compiler.check.ArithmeticCheck.of",
                    "which operands an operator takes and what it answers, which is a question"
                            + " about the operator itself"),
            new Held("souther.compiler.abort.AbortSites.arithmetic",
                    "which AbortKind a Core.Binary can end without a value for, which the operator"
                            + " alone answers for + - * and needs the answered type for too for /"),
            new Held("souther.compiler.abort.AbortSites.arithmeticType",
                    "the same, for the answered type / dispatches on before it asks the operator"),
            new Held("souther.compiler.abort.AbortSites.whateverItsTypes",
                    "the same, for an operator whose answer turns on no type"),
            new Held("souther.compiler.abort.AbortSites.ofAnOperatorOfAnyType",
                    "the same, of the sites every typing the operator is admitted at is written"
                            + " as, for a tree whose operands carry no type"),
            new Held("souther.compiler.abort.AbortSites.ofAnOperatorAnswering",
                    "the same, at the type the operator answers, for a tree whose operators are"
                            + " read to answer a type and whose operands are not"),
            new Held("souther.compiler.check.LibraryEndings.Reading.OfTheBody.operator",
                    "hands the operator a library operation's body writes to AbortSites, which"
                            + " answers what it ends a run for and where it answers, and names"
                            + " the whole-number arithmetic among them as a site the library's"
                            + " proofs are asked of"),
            new Held("souther.compiler.check.LibraryEndings.Reading.OfTheBody.itself",
                    "takes the operator a library operation's body writes, and its operands, off"
                            + " the term, to hand on"),
            new Held("souther.compiler.check.LibraryEndings.Reading.ofTheBody",
                    "asks WhereAnOperatorAnswers where an Int sum answers, for the whole numbers"
                            + " a library operation's body works out"),
            new Held("souther.compiler.abort.AbortSites.completionOfAnOperator",
                    "which operator answers where the collection it answers fits, and of which"
                            + " operands: the join of two lists"),
            new Held("souther.compiler.check.WhatARunMayEndFor"
                    + ".completionApartFromTheClosuresWrittenAtIt",
                    "hands an operator the analysis reads to AbortSites, which answers where it"
                            + " answers"),
            new Held("souther.compiler.semantics.WhereAnOperatorAnswers.ofAnOperator",
                    "on which operands an operator answers a value, which the operator and the"
                            + " types it answers and takes alone say"),
            new Held("souther.compiler.semantics.WhereAnOperatorAnswers.ofATotal",
                    "names the addition a total the library adds up exactly is held to its type"
                            + " as, for every reader of where such a total answers"),
            new Held("souther.compiler.check.PathCompletion.whereItAnswers",
                    "hands the operator to WhereAnOperatorAnswers, which says on which operands it"
                            + " answers a value, once for every question asked of the evaluation"),
            new Held("souther.compiler.check.PathCompletion.readsWhereItAnswers",
                    "the same, to say whether what was taken in is all of where it answers, and"
                            + " which operand of a product or a quotient that is asked of"),
            new Held("souther.compiler.check.PathCompletion.operationAt",
                    "whether the operator is one a recipe is recorded against, which a product and"
                            + " a quotient are and a sum and a difference are not"),
            new Held("souther.compiler.check.PathCompletion.workedOut",
                    "which side of a connective inside an operand a run works out whenever the part"
                            + " is: the left, and not the right"),
            new Held("souther.compiler.partition.Pullback.operatorsIn",
                    "which operators a body works out, which a sum, a difference and a product"
                            + " are and a comparison is not"),
            new Held("souther.compiler.partition.Pullback.isAnOperator",
                    "which operators a run works out over the numbers of its operands and answers"
                            + " where the number it comes to is held: a sum, a difference and a"
                            + " product, and not a quotient or a comparison"),
            new Held("souther.compiler.partition.FormRange.combined",
                    "what a sum, a difference and a product come to of two runs of numbers, each"
                            + " its own arithmetic of the ends"),
            new Held("souther.compiler.partition.FormRange.asWorkedOut",
                    "a product of two forms is what its factors come to multiplied, and not the"
                            + " ends of the type it is answered in"),
            new Held("souther.compiler.partition.Pullback.exactRangeReadOf",
                    "hands the operator a run works out to the arithmetic of the runs of its"
                            + " operands, where no form says what it comes to"),
            new Held("souther.compiler.partition.FormRange.ofWrittenOut",
                    "puts the runs of the elements of a list written out together by the operator"
                            + " whoever asks names"),
            new Held("souther.compiler.partition.Pullback.productOfWrittenOut",
                    "multiplies the runs of the elements of a list written out, which is the"
                            + " number a product the library multiplies out exactly comes to"),
            new Held("souther.compiler.semantics.WhereAnOperatorAnswers.ofAProduct",
                    "names the multiplication a product the library multiplies out exactly is"
                            + " held to its type as, for every reader of where such a product"
                            + " answers"),
            new Held("souther.compiler.check.WhatARunMayEndFor.theDivisorItAloneStopsOn",
                    "which operand of a quotient it stops a run on, the one it divides by and not"
                            + " the one it divides, where the operator's account says its divisor"
                            + " alone"),
            new Held("souther.compiler.partition.Pullback.comparisonHolding",
                    "which comparison a read of a step stands in, whose arithmetic is the"
                            + " relation it states and not something the step works out beside it"),
            new Held("souther.compiler.check.BinaryElaborator.operandBeside",
                    "what the operator asks of one operand, given the one beside it"),
            new Held("souther.compiler.check.HelperParams.BodyTyping.visitOperand",
                    "types an operand under the operator it stands beside"),
            new Held("souther.compiler.check.ConstantAlgebra.arith",
                    "what the operator computes of two constants"),
            new Held("souther.compiler.reading.Meetings.run",
                    "walks the operands under the operator they are written with"),

            new Held("souther.compiler.semantics.Arithmetic.TheOperator#op",
                    "a library operation declared to compute what an operator computes"),
            new Held("souther.compiler.semantics.OperationFact.IsTheOperator#operator",
                    "a library operation declared to be what an operator comes to over two values"
                            + " of one type"),
            new Held("souther.compiler.semantics.OperationFact.IsTheOperator.<init>",
                    "makes the declaration that a library operation is an operator"),
            new Held("souther.compiler.semantics.OperationFact.IsTheOperator.operator",
                    "hands back the operator a library operation is declared to be"),
            new Held("souther.compiler.check.BoundOperationFact.IsTheOperator#operator",
                    "the operator a library operation was bound as, held to its signature"),
            new Held("souther.compiler.check.BoundOperationFact.IsTheOperator.<init>",
                    "makes the operator a library operation was bound as"),
            new Held("souther.compiler.check.BoundOperationFact.IsTheOperator.operator",
                    "hands back the operator a library operation was bound as"),
            new Held("souther.compiler.check.BoundOperationFacts.operatorOf",
                    "which operator a library operation is, as it was declared"),
            new Held("souther.compiler.check.BoundOperationFacts.operandOf",
                    "the type a library operation takes two of where it is an operator"),
            new Held("souther.compiler.check.BoundOperationFacts.operationFor",
                    "which library operation an operator is over the type it is written over"),
            new Held("souther.compiler.check.BoundOperationFacts.operatorComputedBy",
                    "which operator a library operation computes the arithmetic of, as it was"
                            + " declared"),
            new Held("souther.compiler.check.BoundOperationFacts.putsListsEndToEnd",
                    "whether a library operation is the operator that puts two values end to end,"
                            + " over a list"),
            new Held("souther.compiler.check.OperationFactBinder.bind",
                    "reads the operator a library operation is declared to be and holds it to"
                            + " the operation's signature"),
            new Held("souther.compiler.check.ProvingTheLibrary.proves",
                    "hands the operator a library body is declared to be to the proof that its"
                            + " body answers it"),
            new Held("souther.compiler.proof.LibraryProver.isTheOperator",
                    "whether a library body answers the operator over its two arguments on every"
                            + " run"),
            new Held("souther.compiler.semantics.NumericResult.TheOtherCaseWhen#op",
                    "a library fact stating the case an operation answers something else in, as a"
                            + " comparison against a number: an operator standing for what it"
                            + " means, in a table nothing recognises a comparison out of"),

            new Held("souther.compiler.check.NumericMeaning.Operator#op",
                    "an arithmetic expression keyed by the operator written in it — an operator"
                            + " answering no number is refused where one of these is made, so a"
                            + " comparison is not among the operators this holds"),
            new Held("souther.compiler.check.Terms.written",
                    "makes the term a written binary is, off the operator it was written with,"
                            + " which is an arithmetic one: what reaches it is a divide it names"
                            + " itself and the operator a NumericMeaning.Operator was made with"),
            new Held("souther.compiler.check.Term.Interner.operator",
                    "makes the term an operator over two operands is, and refuses a comparison:"
                            + " what a comparison of two values comes to is decided from what it"
                            + " placed and arrives already stated"),
            new Held("souther.compiler.coverage.SourceOutcome.Compared#op",
                    "the operator an outcome was written with, which is what a report shows"),

            // And what puts each of those where it is: a value is handed its operator when it is
            // made, which is the one call that decides what it will hold for as long as it lives.
            new Held("souther.compiler.ast.Hir.Binary.<init>",
                    "makes the node the resolved tree holds"),
            new Held("souther.compiler.core.Core.Binary.<init>",
                    "makes the node a check produces"),
            new Held("souther.compiler.proof.LibraryTerm.Operator.<init>",
                    "makes the term a library body's operator is read as"),
            new Held("souther.compiler.check.NumericMeaning.Operator.<init>",
                    "makes the arithmetic meaning keyed by an operator, and is what limits which"
                            + " operators one of them may be keyed by to those answering a number"),
            new Held("souther.compiler.coverage.SourceOutcome.Compared.<init>",
                    "makes the outcome a report shows an operator for"),
            new Held("souther.compiler.coverage.Settled.Operator.<init>",
                    "makes the word a numbering says a comparison of a body compares by"),
            new Held("souther.compiler.semantics.Arithmetic.TheOperator.<init>",
                    "makes the fact that a library operation computes what an operator computes,"
                            + " and is what limits that to the operators answering a number"),
            new Held("souther.compiler.semantics.NumericResult.TheOtherCaseWhen.<init>",
                    "makes the fact stating an operation's other case as a comparison"));

    /** What fetches an operator: answered by a call, read out of a field, or named as a constant. */
    private static final List<Held> FETCHED = List.of(
            new Held("souther.compiler.check.SidesBalanced.caseOf",
                    "asks whether a condition on an element compares a field of it for equality"
                            + " with a case"),
            new Held("souther.compiler.check.SidesBalanced.side",
                    "asks the operations that add, by the operator the library says each"
                            + " computes, for the number a walk adds to its total"),
            new Held("souther.compiler.check.ContainerCounts.number",
                    "keeps the three operators that are exact arithmetic over counts, and leaves"
                            + " a number written with any other unread"),
            new Held("souther.compiler.check.ComputedNumber.operated",
                    "keeps the three operators that are exact arithmetic over places, and leaves"
                            + " a number written with any other unread"),
            new Held("souther.compiler.check.ComputedNumber.bounded",
                    "hands the operator a step was written with to the range its operands lie"
                            + " in, a single number being the range of one"),
            new Held("souther.compiler.check.ComputedNumber.Range.operated",
                    "does what each of those three does to the range its operands lie in, for"
                            + " the arithmetic over places and over counts alike"),
            new Held("souther.compiler.check.ComputedNumber.Expr.Operated.operator",
                    "hands back the operator the arithmetic was written with"),
            // Recognising a comparison, which is what carries the claim to everything below.
            new Held("souther.compiler.check.Comparison.of",
                    "asks what the operator places, for a binary of a checked body"),
            new Held("souther.compiler.inputs.ComparedNumber.of",
                    "the same, for any binary a walk over the input space met"),
            // Reading a term for what it says, where the operator is part of what it says.
            new Held("souther.compiler.check.TermMeaning.project",
                    "puts it among what two readings of a term are compared by: two comparisons"
                            + " differing in it say different things"),
            // Rebuilding a tree, which carries the operator across unchanged.
            new Held("souther.compiler.ast.Hir.atSlots",
                    "copies it into the node it is rebuilding"),
            new Held("souther.compiler.core.Core.atSlots",
                    "copies it into the node it is rebuilding"),
            new Held("souther.compiler.check.HelperInliner.inlineNamed",
                    "copies it into the node a spliced helper becomes"),
            new Held("souther.compiler.check.ValuePlan.isShortCircuit",
                    "asks whether what stands on the right of an operator is reached only for some"
                            + " of what reaches the left, which is what bounds where a value may be"
                            + " materialised"),
            new Held("souther.compiler.check.HelperInliner.read",
                    "copies it into the node it is rebuilding, and asks the question above of a"
                            + " binary so that the right of a short-circuit is written as a region"
                            + " of its own"),
            new Held("souther.compiler.check.HelperInliner.rename",
                    "the same, under a renaming of what the body bound"),
            new Held("souther.compiler.check.BinaryElaborator.arithmetic",
                    "writes it into the checked node, and into the one inside a construction where"
                            + " the answer is a newtype"),
            new Held("souther.compiler.check.Resolve.expr",
                    "writes what that answered into the node the resolved tree holds"),

            // Handing it on to something that answers about it.
            new Held("souther.compiler.check.HelperParams.BodyTyping.visit",
                    "hands it to what types an operand standing beside it"),
            new Held("souther.compiler.check.Terms.numericMeaningOf",
                    "asks whether it computes a number, and keys the meaning by it"),
            new Held("souther.compiler.check.Terms.namedByRule", "asks whether it computes a number"),
            new Held("souther.compiler.check.Terms.termOf",
                    "hands it to the interner, for a value HowAValueIsMade says an operator is"
                            + " what makes it"),
            new Held("souther.compiler.check.Terms.joinedText",
                    "asks whether it joins two texts, so that a fact about a text written joined is"
                            + " filed under the text it comes to"),
            new Held("souther.compiler.check.Term.foldedWhole",
                    "does the sum, the difference or the product of two written whole numbers, so"
                            + " that a divisor is read as the number it comes to and not as it was"
                            + " spelled"),
            new Held("souther.compiler.check.Term.formOfWhatIsHanded",
                    "keeps the sum, the difference and the product by a written number, the three"
                            + " that leave what a closure makes of an element a form of its"
                            + " fields, so that a rule's total of it is the term a body's is"),
            new Held("souther.compiler.check.Terms.asOperator",
                    "reads the operator an arithmetic meaning was keyed by"),
            new Held("souther.compiler.check.Terms.openedKey", "the same, for the term it keys"),
            new Held("souther.compiler.check.WhatATotalIsMadeOf.multiplicationsAmong",
                    "asks whether a written value is a multiplication, which a total over what"
                            + " several totals walk between them is equal to, however it was"
                            + " grouped"),
            new Held("souther.compiler.check.WhatATotalIsMadeOf.multipliedOf",
                    "the same, for each factor of one"),
            new Held("souther.compiler.check.Terms.recipeFor", "the same, for the recipe it names"),
            new Held("souther.compiler.check.NumericMeanings.of",
                    "keys an arithmetic meaning by the operator a library operation computes"),
            new Held("souther.compiler.check.DischargeRules.formOperations",
                    "asks which operator a library operation is defined as"),
            new Held("souther.compiler.coverage.CoverageSites.Walk.number",
                    "records the operator an outcome was written with, which is what a report shows"),
            new Held("souther.compiler.coverage.ExecutableIdentity.say",
                    "what a comparison does, written into what says whether two bodies do the same"
                            + " thing: two bodies alike but for which way they compare are two"
                            + " bodies, and a run recorded against one says nothing about the"
                            + " other"),
            new Held("souther.compiler.copied.CopiedIdentity.expr",
                    "what a comparison or an arithmetic does, written into what a reader copied of"
                            + " another module's definition: a copy that computes another way is"
                            + " another copy, and a reader built from the first answers otherwise"),
            new Held("souther.compiler.coverage.ArmWord.of",
                    "writes the operator into the words a report shows for an arm"),
            new Held("souther.compiler.reading.Meetings.run",
                    "gathers the operands one operator reaches, which is what it is asked about"),
            new Held("souther.compiler.check.PathReachability.unansweredAt",
                    "names the operator in what it says went unanswered"),
            new Held("souther.compiler.check.TheOtherCase.conditionAt",
                    "composes the comparison a library fact states its other case by, out of the"
                            + " operator that fact holds: what is written there is read back as a"
                            + " comparison by everything downstream, and nothing recognised it"),

            // Handing the operator to the one reading of what a connective composes. Each of these
            // has the operator only as far as that call: what it asks afterwards is of the
            // composition, and where a polarity is carried it is applied to the composition.
            new Held("souther.compiler.check.ClauseExpr.of",
                    "the composition under the polarity the tree is read with, which the shape it"
                            + " makes carries so that nothing below it holds the operator"),
            new Held("souther.compiler.check.ClauseHelpers.expandedOver",
                    "writes a clause back into the nodes its author joined its parts with, which is"
                            + " the operator copied out of the node it was written at. Nothing here"
                            + " asks what it means: the shape being walked already said these two"
                            + " are parts of one clause"),
            new Held("souther.compiler.check.ClauseHelpers.shaped",
                    "the shape an author wrote a clause in, which is walking into what composes"
                            + " both halves. The one walk that says what the parts are; everything"
                            + " else about them is read off the shape it leaves"),
            new Held("souther.compiler.partition.Condition.of",
                    "the composition, which the shape it makes carries"),
            new Held("souther.compiler.partition.Condition.Joined.rightRunsWhenLeftIs",
                    "asks which way the left of a joined condition comes out where its right is"
                            + " evaluated, which the operator says and what the two state together"
                            + " does not"),
            new Held("souther.compiler.partition.MeaningsOfABodyReading.walk",
                    "where a short-circuit's left operand is the truth a reader of the tree that"
                            + " runs takes in before its right one, which is a site to file what"
                            + " the operand states at"),
            new Held("souther.compiler.partition.Pullback.joined",
                    "the composition of what a condition states, joined as the proposition the"
                            + " two halves make"),
            new Held("souther.compiler.partition.AnEmptinessCheck.addedUp",
                    "names the addition, the one way of putting sizes together that is nought"
                            + " exactly where each is and one or more exactly where one is"),
            new Held("souther.compiler.check.RemainderOfAShiftedValue.SumOrDifference.of",
                    "asks whether a value is a sum or a difference, as written or as the library's"
                            + " operation that computes the same, so a place moved by a number is"
                            + " read however the moving was spelled"),
            new Held("souther.compiler.partition.Pullback.ofACountOfWholeUnits",
                    "writes the steps from one value to another as the difference of the two, so"
                            + " that a comparison of a count of whole units is read where any"
                            + " comparison of a difference is"),
            new Held("souther.compiler.partition.Pullback.onEachStretch",
                    "writes what a moved remainder is on a stretch of the place's remainder as the"
                            + " place's moved by a number, so that its comparison with another"
                            + " value is read where any comparison of a sum is"),
            new Held("souther.compiler.partition.Pullback.productAt",
                    "asks whether the expression the arithmetic stopped at is the product it"
                            + " stopped for, so the two numbers multiplied are read as one"),
            new Held("souther.compiler.partition.Pullback.isTheSideAsWritten",
                    "asks whether the operator the arithmetic stopped at is the whole of the side,"
                            + " as the side or as the library's call it was read as, so a product"
                            + " is one line however it was written"),
            new Held("souther.compiler.partition.AffineReading.1.composedAsAProduct",
                    "tells the multiplication of two whole numbers the run works out as it was"
                            + " written, so that a row where it stops is not taken as computed"),
            new Held("souther.compiler.check.QuotientByAValue.operated",
                    "writes the number times the divisor as the source would, through the rule"
                            + " for the operator, so that the comparison is read where any"
                            + " comparison of a product is"),
            new Held("souther.compiler.check.OrderOfElements.walk",
                    "asks whether two values compared for sameness hold something whose"
                            + " sameness turns on the order a list holds its elements in"),
            new Held("souther.compiler.check.QuotientByAValue.timesTheDivisor",
                    "names the two operators the number times the divisor is written with"),
            new Held("souther.compiler.check.QuotientByAValue.ofAQuotient",
                    "asks whether a side is a quotient moved and weighed by numbers, so that its"
                            + " comparison with a number is read as the dividend's with a number"
                            + " times the divisor"),
            new Held("souther.compiler.check.Terms.aWholeNumberOfAQuotient",
                    "asks whether what a narrowing to a whole number rounds is a quotient, which"
                            + " is then a quotient rounded to the scale nought"),

            // Which operand runs when, asked of the operator itself rather than of what it
            // composes: the two are answered by the same two operators and are not one question.
            new Held("souther.compiler.partition.ComparisonReadings.walk",
                    "walks both sides of a conjunction and of a disjunction, each under what the"
                            + " other side leaves"),
            new Held("souther.compiler.partition.ComparisonReadings.wayTo",
                    "reads the right side of a conjunction or a disjunction as run only where the"
                            + " left leaves the answer open, for the way to a call made inside it"),

            // Which of a condition's parts decide the fork, which the two connectives are what
            // divides: either side coming out the wrong way is the whole answer, so a rule about
            // either is a rule the fork tests.
            new Held("souther.compiler.partition.ConditionSkeleton.cut",
                    "asks whether the operator joins two conditions, for cutting a condition into"
                            + " the parts a rule can be about"),

            // Which operand runs when, which is the enum's own answer.
            new Held("souther.compiler.core.Evaluated.inOrder",
                    "asks the enum which way the left has to come out for the right to run"),
            new Held("souther.compiler.check.DataChecker.collectConstructions",
                    "asks the enum whether the right operand runs on every run, for which"
                            + " constructions building a value runs"),
            new Held("souther.compiler.flow.ValueArrivals.meant",
                    "asks the enum whether the right operand runs on every run"),
            new Held("souther.compiler.flow.ValueArrivals.through", "and which way it runs under"),
            new Held("souther.compiler.reading.CoverageRead.descend",
                    "asks the enum whether the right operand runs on every run"),
            new Held("souther.compiler.reading.CoverageRead.rightOf", "and which way it runs under"),
            new Held("souther.compiler.reading.Meetings.meetingAt",
                    "asks the enum whether the operator stops early"),
            new Held("souther.compiler.reading.Meetings.at",
                    "asks the enum whether the operator compares, which is what a count handed to"
                            + " it is made into a statement by"),
            new Held("souther.compiler.reading.WaysOfACount.of",
                    "asks the enum whether the operator compares, which is what a count set"
                            + " against a number the body writes is made into the ways it comes"
                            + " out by"),
            new Held("souther.compiler.reading.ValueChoices.of",
                    "asks the enum whether the operator stops early, which a conjunction does and"
                            + " a comparison does not: what an if decides by is one comparison only"
                            + " if it is not one"),
            new Held("souther.compiler.reading.ElementEvaluations.of",
                    "asks the enum whether the operator stops early, which a conjunction does and"
                            + " a comparison does not: what keeps an element is one comparison"
                            + " only if it is not one"),
            new Held("souther.compiler.check.PathReachability.walk",
                    "asks the enum whether there is a right side that runs on some runs and not"
                            + " others"),
            new Held("souther.compiler.check.PathReachability.exitsOf",
                    "asks the enum whether there is a right side that runs on some runs and not"
                            + " others, since only such an operator has exits of its own"),
            new Held("souther.compiler.check.PathReachability.shortCircuitOperands",
                    "asks the enum which way the left has to come out for the right side to run"),

            // What the operator computes, is typed as, or is emitted as.
            new Held("souther.compiler.check.AffineForms.composed",
                    "which arithmetic an expression composes into a form"),
            new Held("souther.compiler.check.AffineForms.quotientTold",
                    "asks the operator's own account whether a quotient it composed can still"
                            + " stop a run, so that a reading says it did not tell of every"
                            + " operation"),
            new Held("souther.compiler.check.AffineForms.whereAFormItIsHandedAnswers",
                    "asks whether a library call computes what an operator does, so that it is"
                            + " held to where the answer has a place as the operator is"),
            new Held("souther.compiler.check.AffineForms.whereItAnswers",
                    "asks the operator's own account where an operation a walk composed answers,"
                            + " for every reading that asks a row to get past what it is told"),
            new Held("souther.compiler.partition.NumbersOnTheWayToATotal.noMoreThanItAnswers",
                    "asks whether every operation a closure applied to each element works out is"
                            + " an addition or a product by a written number, whose numbers then"
                            + " lie between nought and what the closure answers"),
            new Held("souther.compiler.partition.AffineReading.isAQuotientByAValue",
                    "asks whether the stopped expression is a quotient and where the operator's"
                            + " own account says it answers, so that its operands are told with"
                            + " the rest and its own stop is the quotient's"),
            new Held("souther.compiler.partition.AddedOfEachElement.Reader.partOf",
                    "reads what a step or a closure works out of each element as the tree of"
                            + " operations it is written as: an operation not written is one no"
                            + " run can stop at, and one written is one a run works out"),
            new Held("souther.compiler.partition.AddedOfEachElement.movesOneWay",
                    "asks whether a step is the answer so far with one part of the element added or"
                            + " taken away, so that every answer on the way lies between the seed"
                            + " and the answer"),
            new Held("souther.compiler.partition.AddedOfEachElement.nameThatIsTheTotal",
                    "asks whether the answer is a name added to the answer so far from nought,"
                            + " whose value is then the total on a row of one element"),
            new Held("souther.compiler.partition.AddedOfEachElement.Worked#op",
                    "the operation a step works out of two parts of an element, held in the"
                            + " order it is written"),
            new Held("souther.compiler.partition.AddedOfEachElement.Worked.<init>",
                    "refuses an operation of an element's part that is no sum, difference or"
                            + " product"),
            new Held("souther.compiler.partition.AddedOfEachElement.Worked.op",
                    "hands out the operation a step works out of two parts"),
            new Held("souther.compiler.partition.AddedOfEachElement.ofAJoin",
                    "makes what the walk joining two maps works out of each entry: the answer so"
                            + " far plus a product"),
            new Held("souther.compiler.partition.AddedOfEachElement.addsTo",
                    "asks whether the answer so far is added along sums and differences from"
                            + " the top, and taken from nothing"),
            new Held("souther.compiler.partition.AddedOfEachElement.heldOverEveryStep",
                    "works out where the answer so far lies after the most steps there are: what a"
                            + " step moves it by, times how many steps, added to the seed"),
            new Held("souther.compiler.partition.WorkedOutToReachIt.whatATotalComesTo",
                    "works out where a total lies: what each element comes to times the most"
                            + " elements there are, or those of a list written out added up"),
            new Held("souther.compiler.partition.WorkedOutToReachIt.originNotYetAsked",
                    "asks whether a value is a quotient by a whole number, which lies where what"
                            + " it divides does divided by what it divides by"),
            new Held("souther.compiler.partition.WorkedOutToReachIt.answersOfAChoice",
                    "asks the enum whether the operator compares, and what relation it states,"
                            + " which is what a step of a walk that chooses by a comparison of"
                            + " the element and what it carried answers of them where that holds"),
            new Held("souther.compiler.partition.WorkedOutToReachIt.whatItComesTo",
                    "hands the operator a run works out to the arithmetic of the numbers its"
                            + " operands come to, for whether it passes its type"),
            new Held("souther.compiler.partition.AddedOfEachElement.Checker.checked",
                    "works out what each operation of an element's part comes to from what its"
                            + " operands do, and asks whether a sum with the answer so far from"
                            + " nought is the total"),
            new Held("souther.compiler.inputs.WrittenOperation.operandsOf",
                    "asks whether an expression is one sum, difference or product of whole numbers"
                            + " or decimals, by the operator or the library's operation"),
            new Held("souther.compiler.partition.AffineReading.1.addsAWrittenWholeNumber",
                    "asks whether a walk's step is the answer so far plus a written whole number,"
                            + " so that every answer so far lies between the seed and the answer"),
            new Held("souther.compiler.check.HowAValueIsMade.operatorOf",
                    "asks whether it joins two texts or lists, and puts any other that is no"
                            + " comparison among what tells two values of the same operands"
                            + " apart"),
            new Held("souther.compiler.check.HowAValueIsMade.Operated#op",
                    "the operator a value is made by, which tells it from another made of the"
                            + " same operands"),
            new Held("souther.compiler.check.HowAValueIsMade.Operated.<init>",
                    "says a value is made by it"),
            new Held("souther.compiler.check.HowAValueIsMade.Operated.op",
                    "answers it to who names the value"),
            new Held("souther.compiler.inputs.InputNumber.lookedUpBy",
                    "asks whether a walk's step adds the entry's value times the lookup of the"
                            + " entry's key in another map, with a written nought where it holds"
                            + " none, as it is written"),
            new Held("souther.compiler.partition.Pullback.divisionBy",
                    "finds the quotient by the divisor a quotient's analysis read, among the"
                            + " expressions the comparison was written with"),
            new Held("souther.compiler.check.BinaryElaborator.elaborateBinary",
                    "what the operator makes of its operands' types"),
            new Held("souther.compiler.check.BinaryElaborator.operand",
                    "asks whether the operator joins two conditions, which is the one thing an"
                            + " operand can be held to before the one beside it has been read"),
            new Held("souther.compiler.check.ConstantAlgebra.binary",
                    "what the operator computes of two constants, and — for the six that compare —"
                            + " what it placed, which is what the fold is asked for instead of the"
                            + " operator"),
            new Held("souther.compiler.check.ConstEval.binary",
                    "hands the operator of a written binary to the algebra that folds it — twice,"
                            + " once to ask whether the left operand settles it and once for what"
                            + " the two come to. Nothing here asks what the operator means"),
            new Held("souther.compiler.check.FoldedValue.binary",
                    "the same, on the tree the rules are discharged over and the one an input is"
                            + " read on: the operator is carried to the one algebra that folds it,"
                            + " and this reads nothing of it"),
            new Held("souther.compiler.check.FoldedValue.at",
                    "works out the answer a library operation's case writes over its arguments,"
                            + " a weighed sum, by the one algebra that folds an operator"),
            new Held("souther.compiler.check.ConstantAlgebra.settledByTheLeft",
                    "which operators answer from their left operand alone, which is what says"
                            + " whether the one beside it is read at all"),
            new Held("souther.compiler.check.AnOperationApplied.of",
                    "which operation the joining operator is, which the library declares it as,"
                            + " so what that operation says is said of the operator"),
            new Held("souther.compiler.core.GrowingFold.appended",
                    "what a fold appends, which is what joining strings is"),
            new Held("souther.compiler.codegen.BodyGen.binary",
                    "which instructions the operator is emitted as, and — for the six it emits a"
                            + " comparison for — the recognition everything below it holds"),
            new Held("souther.compiler.codegen.BodyGen.placedNothing",
                    "names the operator in what it says of a comparison that placed nothing"),

            // And whether it compares at all, asked of the one place that says so — by a reader
            // recognising a comparison, and by no reader below one.
            new Held("souther.compiler.check.Relates.twoPositions",
                    "asks the enum whether the operator compares, for a rule that stands one"
                            + " position against another"),

            // Handing back the operator a value of one's own holds.
            new Held("souther.compiler.ast.Hir.Binary.op", "hands back what the node holds"),
            new Held("souther.compiler.core.Core.Binary.op", "hands back what the node holds"),
            new Held("souther.compiler.proof.LibraryTerm.Operator.op",
                    "hands back what the term holds"),
            new Held("souther.compiler.proof.LibraryTerms.read",
                    "copies it out of the resolved tree into the term a library body is read as"),
            new Held("souther.compiler.proof.AppliedClosures.Walking.walk",
                    "asks whether what stands on the right of an operator is reached only for some"
                            + " of what reaches the left, which is whether a closure applied there is"
                            + " applied on every run of the step around it"),
            new Held("souther.compiler.proof.AppliedClosures.Walking.stopping",
                    "asks which of the two joins a step answers, which is where a walk from a"
                            + " truth stops applying its closure"),
            new Held("souther.compiler.proof.AppliedClosures.answersOneMore",
                    "asks whether a step answers a part of what it carries with one added, which"
                            + " is what makes that part count the elements walked"),
            new Held("souther.compiler.check.NumericMeaning.Operator.op",
                    "hands back the operator an arithmetic meaning is keyed by"),
            new Held("souther.compiler.coverage.SourceOutcome.Compared.op",
                    "hands back the operator an outcome was written with"),
            new Held("souther.compiler.coverage.Settled.Operator.op",
                    "hands back the operator a body's comparison compares by"),
            new Held("souther.compiler.semantics.Arithmetic.TheOperator.op",
                    "hands back the operator a library operation computes"),
            new Held("souther.compiler.semantics.NumericResult.TheOtherCaseWhen.op",
                    "hands back the operator a library fact states its other case by"),
            new Held("souther.compiler.check.DischargeRules.operator",
                    "reads the operator a library operation is declared to compute"),
            new Held("souther.compiler.check.AnOperationApplied.theOperatorItComputes",
                    "hands a reader of an application the operator its operation is declared to"
                            + " compute, so none of them names a kernel to know it"),
            new Held("souther.compiler.semantics.Arithmetic.writtenAs",
                    "answers with the operator the language writes an arithmetic as, which is none"
                            + " for an arithmetic it writes no operator for"),
            new Held("souther.compiler.semantics.Arithmetic.TheOperator.writtenAs",
                    "hands back the operator such an arithmetic is: it is the one it computes"),
            new Held("souther.compiler.check.BoundOperationFacts.writtenAs",
                    "indexes the operations by the operator each of their arithmetics is written"
                            + " as, once, where the facts are gathered"),
            new Held("souther.compiler.check.BoundOperationFacts.computing",
                    "looks an operator up in that index, for a reader holding an operator and"
                            + " wanting the operations whose accounts say how such a number is"
                            + " read"),
            new Held("souther.compiler.check.NumericMeasures.writing",
                    "asks which operations compute what that operator computes, and tells them"
                            + " apart by the number this call answered"),

            // Naming a constant, which is the other way to come by one.
            new Held("souther.compiler.check.Resolve.binOp",
                    "names the constant the parsed tree's own operator denotes, which is the one"
                            + " place the two vocabularies are held together: both sides written"
                            + " out, so an operator added to what may be written stops the compile"
                            + " until somebody says what it means here"),
            new Held("souther.compiler.check.Conditions.asSizeComparison",
                    "writes the equality an emptiness check means: a size stood against nought"),
            new Held("souther.compiler.check.TruthRestatement.of",
                    "asks whether the operator is the equality or the disequality, for a comparison"
                            + " one side of which is a written truth value: which of the two it is"
                            + " and which value was written are together what says whether such a"
                            + " comparison states the other side or denies it"),
            new Held("souther.compiler.check.Conditions.AsPolar.theSameValue",
                    "writes the equality a fact is keyed by, which the claim said this comparison"
                            + " states"),
            new Held("souther.compiler.check.Conditions.AsPolar.below",
                    "writes the order a fact is keyed by, with the sides the way the claim wanted"
                            + " them"),
            new Held("souther.compiler.check.Conditions.AsPolar.canonical",
                    "the one place a canonical comparison is spelled as a node: written over"
                            + " nothing the source holds, because a statement stands nowhere"),
            new Held("souther.compiler.check.Term.Interner.AsTerms.below",
                    "the one order a term is written in, which the claim exchanged the sides for"),
            new Held("souther.compiler.check.Term.Interner.closureAnswering",
                    "writes the statement that holds of a set of whole numbers the one way, as the"
                            + " order of a value below a whole number and the equality: above 2 and"
                            + " at least 3 are one statement of whole numbers"),
            new Held("souther.compiler.check.Term.Interner.closureAnsweringBoth",
                    "writes both of two statements of one element or one entry as the operator"
                            + " that joins them is written, so a filter of a filter and the two"
                            + " statements written together are one term"),
            new Held("souther.compiler.check.Terms.additiveLeaves",
                    "takes an expression through sums and differences to the values it is made of,"
                            + " which are the ones a form over it is written over: a walk among"
                            + " them says what the path puts on its answer of the container it"
                            + " walked"),
            new Held("souther.compiler.check.Term.runsOfAStatement",
                    "reads which whole numbers a statement holds of, from the order of a value"
                            + " below a whole number, the equality, and what joins and denies them"),
            new Held("souther.compiler.check.Terms.repeating",
                    "writes the multiplication a repeated accumulation comes to"),
            new Held("souther.compiler.semantics.OperationFacts.declared",
                    "the library's own table, naming the operator each arithmetic operation"
                            + " computes"),
            new Held("souther.compiler.semantics.OperationFacts.computesInTheCaseCarrying",
                    "the same, for an operation whose other case is stated as a comparison"),
            new Held("souther.compiler.check.OperationFactBinder.holdNumericResult",
                    "carries the operator that fact states its other case by across into the"
                            + " bound fact, unchanged: what changes in the binding is the argument"
                            + " it compares, not how"),
            new Held("souther.compiler.check.ArithmeticCheck.of",
                    "names the constants it has rules for, against the operator it was handed"),
            new Held("souther.compiler.proof.Value.Arithmetic.op",
                    "hands out the operator a number a body computes was written with"),
            new Held("souther.compiler.proof.Value.Arithmetic.<init>",
                    "takes the operator a number a body computes was written with"),
            new Held("souther.compiler.proof.Reading.casesOf",
                    "reads an operator a library body writes into what it computes or states"),
            new Held("souther.compiler.proof.LibraryTerm.forEachPart",
                    "hands on the two operands an operator of a library body is made of"),
            new Held("souther.compiler.proof.LibraryProver.typeOf",
                    "reads the type a number a library body computes is of off the operator and"
                            + " its operands: a quotient is a Rational"),
            new Held("souther.compiler.proof.LibraryProver.ofTheSameType",
                    "takes the number a negation negates, to read the type of what it answers"),
            new Held("souther.compiler.proof.Reading.operated",
                    "what an operator a library body writes comes to over the two values it was"
                            + " handed: a number computed, or a statement of how they stand"),
            new Held("souther.compiler.proof.Reading.negated",
                    "names the subtraction from nought a negation is"),
            new Held("souther.compiler.proof.Reading.number",
                    "names the addition and the subtraction a number of a proof is a sum of"),
            new Held("souther.compiler.proof.Collect.visit",
                    "walks into both operands of a number a body computes, without asking which"
                            + " operator it is"),
            new Held("souther.compiler.proof.LibraryProver.walksIn",
                    "the same, looking for a walk among the operands"),
            new Held("souther.compiler.proof.LibraryProver.divisorOf",
                    "takes the divisor of a quotient a library body computes, to ask whether it"
                            + " is ever nought where the quotient is worked out"),
            new Held("souther.compiler.proof.Substituted.value",
                    "puts one value in place of another in both operands of a number a body"
                            + " computes, keeping the operator it was written with"),
            new Held("souther.compiler.proof.WhatItAccumulates.combined",
                    "names the operator a body writes the step of an accumulation with, which is"
                            + " what the accumulation it is stated to be says the step is"),
            new Held("souther.compiler.check.KeyedAccumulation.AStep.stepOf",
                    "names the addition and the subtraction a step that moves a counter by a"
                            + " constant is written with, and the counter is no other step"),
            new Held("souther.compiler.partition.DecisionSubjects.what",
                    "spells the operator a value a dependency was asked about is worked out with,"
                            + " as part of naming the question; nothing asks what it means"),
            new Held("souther.compiler.stdlib.TheWalksBody.isTheNext",
                    "names the addition the walk moves to its next index by"),
            new Held("souther.compiler.proof.WhereTheElementsCameFrom.oneMore",
                    "names the addition a count of the elements walked moves by at each step"),
            new Held("souther.compiler.check.BinaryElaborator.operandBeside",
                    "names the two that scale a newtype"),
            new Held("souther.compiler.check.Elaborator.answersATruth",
                    "asks whether an operator compares or joins two conditions, which is when what"
                            + " it answers is a Bool with neither operand's type known"),
            new Held("souther.compiler.check.LeftToReaders.isOfAStatedType",
                    "asks whether an operator joins two conditions, whose operands are each a Bool"
                            + " whatever stands beside them"),
            new Held("souther.compiler.check.LeftToReaders.isOfItsOperands",
                    "names the one that hands on to its operands what is expected of it"),
            new Held("souther.compiler.codegen.BodyGen.arithmetic",
                    "names the operator whose quotient is exact, which is what decides between a"
                            + " carrier's kernel and the exact arithmetic's"),
            new Held("souther.compiler.codegen.BodyGen.exactly",
                    "names which exact kernel each operator reaches, so an operator with none says"
                            + " so rather than being emitted as whichever name a caller passed"),
            new Held("souther.compiler.check.Term.Interner.operator",
                    "names the constants the canonical terms are keyed by, which is the"
                            + " six-into-three the reading of a guard now takes from what was"
                            + " placed"),
            new Held("souther.compiler.check.ConstantAlgebra.computed",
                    "names the sum, the difference and the product a decimal operation of the"
                            + " library computes, which the fold gives the arithmetic the"
                            + " operators have"),
            new Held("souther.compiler.check.WhatAClauseNeeds.workJoined",
                    "asks what an operator joining two conditions joins them by, which is how a"
                            + " false part carries on to the whole clause; any other operator says"
                            + " nothing of the lookup or of the elements being apart"),
            new Held("souther.compiler.coverage.DecisionSources.Rules.isTheirVerdict",
                    "names the conjunction and the disjunction, the two forms that join the"
                            + " answers of the rules a declaration was handed into one truth;"
                            + " any other operator reads something the declaration holds itself"),
            new Held("souther.compiler.check.ElementStatements.both",
                    "asks the join of two conditions for its operator, which puts two statements a"
                            + " container makes of its elements together as its author joined"
                            + " them"),
            new Held("souther.compiler.partition.LineDownATree.Reading.holdsTheValue",
                    "names the equality, the one comparison that is whether a field of a node is"
                            + " the value handed beside it; an order, an inequality or a"
                            + " connective is another search"),
            new Held("souther.compiler.partition.StopPastTheRepresentation.nameOf",
                    "names the join of two texts as it is written, the one operator that ends a"
                            + " run only past what a String holds; which operators do is asked of"
                            + " the owner of where a run ends, and this only says the one found"),
            new Held("souther.compiler.partition.StopsOfABody.ownOperation",
                    "reads a step's own sum, difference or product by a number written as its"
                            + " operator over what each operand comes to, which is the operation"
                            + " whose ends a run at the step may go past"),
            new Held("souther.compiler.partition.StopsOfABody.keeping",
                    "adds what each element of a list written out comes to, the sum being what"
                            + " the total over the list works out"));

    @Test
    void everythingWithAnOperatorIsWrittenDownWithAReason() {
        assertEquals(declared(everything()), found(hasAnOperator()),
                "an operator reaching somewhere new is a line to be written here with what it is"
                        + " wanted for. What each of these has one for: " + why(everything()));
    }

    /** The two parts above as the one list they are, since a method is often both. */
    private static List<Held> everything() {
        Map<String, Held> out = new LinkedHashMap<>();
        HANDED_IN.forEach(each -> out.putIfAbsent(each.what(), each));
        FETCHED.forEach(each -> out.putIfAbsent(each.what(), each));
        return List.copyOf(out.values());
    }

    /**
     * Everything with an operator: a field of that type, and a method whose signature names one or
     * whose code does.
     */
    private static List<String> hasAnOperator() {
        List<String> out = new ArrayList<>();
        forEachClass((owner, model) -> {
            // Every way a class names a type is written in its constant pool, so a class whose pool
            // never spells the operator names it nowhere — in no signature, no field and no
            // instruction — and its code is not read.
            if (!spellsTheOperator(model)) {
                return;
            }
            for (MethodModel method : model.methods()) {
                boolean has = method.methodType().stringValue().contains(BIN_OP);
                for (CodeElement element
                        : method.code().map(code -> code.elementList()).orElse(List.of())) {
                    has |= element instanceof Instruction one && namesTheOperator(one);
                }
                if (has) {
                    out.add(owner + "." + method.methodName().stringValue());
                }
            }
            for (FieldModel field : model.fields()) {
                if (field.fieldType().stringValue().contains(BIN_OP)) {
                    out.add(owner + "#" + field.fieldName().stringValue());
                }
            }
        });
        return out;
    }

    /**
     * Whether one instruction names the operator.
     *
     * <p>An instruction either carries a symbolic reference or it does not, and which ones do is the
     * class file format's answer rather than anybody's. <b>Written without a default, so that it is
     * javac's answer here too.</b> The kinds are sealed: an arm left out is a compile error, and an
     * instruction the format grows later is a compile error the day the runtime is raised. Read off
     * a list somebody typed, this said there was no other way to name a type four times over, and
     * there was one each time.
     *
     * <p>What each arm says is only whether that kind of instruction can name a type. The ones that
     * cannot are the ones that move, compute or jump: what they work on is already on the stack, and
     * where it was put there is the arm that answers.
     */
    private static boolean namesTheOperator(Instruction instruction) {
        return switch (instruction) {
            // Carries one.
            case InvokeInstruction call -> names(call.owner().asInternalName())
                    || names(call.type().stringValue());
            case FieldInstruction field -> names(field.owner().asInternalName())
                    || names(field.type().stringValue());
            case TypeCheckInstruction cast -> names(cast.type().asInternalName());
            case NewObjectInstruction made -> names(made.className().asInternalName());
            case NewReferenceArrayInstruction made -> names(made.componentType().asInternalName());
            case NewMultiArrayInstruction made -> names(made.arrayType().asInternalName());
            case ConstantInstruction constant -> names(String.valueOf(constant.constantValue()));
            case InvokeDynamicInstruction dynamic -> names(dynamic.type().stringValue())
                    || dynamic.bootstrapArgs().stream()
                            .anyMatch(each -> names(String.valueOf(each)));

            // Names a type that is never one of ours: an array of a primitive.
            case NewPrimitiveArrayInstruction _ -> false;

            // Carries no reference at all. Each works on what is already on the stack, on a number,
            // or on where to go next — and where what it works on was put there is an arm above.
            case ArrayLoadInstruction _, ArrayStoreInstruction _, BranchInstruction _,
                    ConvertInstruction _, DiscontinuedInstruction _, IncrementInstruction _,
                    LoadInstruction _, LookupSwitchInstruction _, MonitorInstruction _,
                    NopInstruction _, OperatorInstruction _, ReturnInstruction _,
                    StackInstruction _, StoreInstruction _, TableSwitchInstruction _,
                    ThrowInstruction _ -> false;
        };
    }

    /** Whether a name or a descriptor is the operator's, an array of them and a member of it
     *  included. */
    private static boolean names(String what) {
        return what.contains(BIN_OP) || what.equals(OPERATOR) || what.startsWith(OPERATOR + ".");
    }

    private static Map<String, String> declared(List<Held> held) {
        Map<String, String> out = new TreeMap<>();
        held.forEach(each -> out.put(each.what(), ""));
        return out;
    }

    private static Map<String, String> why(List<Held> held) {
        Map<String, String> out = new LinkedHashMap<>();
        held.forEach(each -> out.put(each.what(), each.why()));
        return out;
    }

    /** What was found, as a map, so that a missing line reads beside the reasons rather than as a
     *  place in a list. */
    private static Map<String, String> found(List<String> what) {
        Map<String, String> out = new TreeMap<>();
        what.forEach(each -> out.put(each, ""));
        return out;
    }

    private interface EachClass {
        void read(String owner, ClassModel model);
    }

    private static boolean spellsTheOperator(ClassModel model) {
        for (PoolEntry entry : model.constantPool()) {
            if (entry instanceof Utf8Entry text && text.stringValue().contains(OPERATOR)) {
                return true;
            }
        }
        return false;
    }

    private static void forEachClass(EachClass each) {
        for (ClassModel model : WhatWasCompiled.compiled().all()) {
            String owner = model.thisClass().asInternalName()
                    .replace('/', '.').replace('$', '.');
            if (owner.equals("souther.compiler.types.BinOp")) {
                // The operator itself, whose own members are what an enum is made of.
                continue;
            }
            if (model.flags().has(java.lang.reflect.AccessFlag.SYNTHETIC)) {
                // A class the compiler wrote, not a place anybody reads an operator: what
                // javac emits to switch over an enum holds one, on behalf of the method that
                // does the switching — and that method is in the list under its own name. An
                // anonymous class is not one of these; it holds what somebody wrote.
                continue;
            }
            each.read(owner, model);
        }
    }

}
