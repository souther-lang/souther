# ADR-0133: An example states a computation's answer, and adequacy is asked of a behavior

Status: Accepted. Revises ADR-0079 and ADR-0088 on what E1902 refuses. Extends ADR-0046 on what an
example may be about and ADR-0132 on what an attached file's helpers are for. What ADR-0077 and
ADR-0092 say a behavior's rows are measured by stands.

## Context

A helper `let` that held a rule could not be given examples (issue #3445): E1902 refused the target.
An author who wanted `inc(0)` pinned down wrote a behavior that did nothing but call `inc`, or wrote
rows of some behavior far enough away that the rule was one of several things the row went through.

The refusal did not come from anything a row needs. A row states inputs and an answer, and a helper
takes inputs and gives an answer. It came from the target being held as a behavior or nothing: a block
whose name reached a behavior carried it, and one whose name did not carried an absence. So everything
that was not a behavior was one case, a helper beside a misspelling, and everything after resolution
that read a target read a behavior's signature, body, dependencies and measures.

## Decision

**What an example is about is said as one of four things**: a behavior, a helper with the number of
inputs it takes, a value, or a name that reaches nothing. Resolution decides it, and what follows
switches over it. The first two can be exampled. A value takes no inputs and is E1902, and a name that
reaches nothing this module declares is E1901.

**A row about a helper is the helper applied.** `(0)` under `example inc` becomes the expression
`inc(0)`, which goes through the passes a row's operand already goes through and is run as a method of
the evaluated classes. No behavior is made up to hold it. The row is numbered as an application where
the source is read, since the author wrote one: the target on the block's first line and the arguments
on the row.

**Each application settles its own types.** A helper whose parameter leaves a type open has no one
signature, so the type a row's expectation is held to is read off that row's application and not off the
helper. The expectation is another method and takes no part in settling the application, so a row that
expects the wrong type is told what came out and is not a type error inside the helper.

**What a row about a helper came to is its own fact.** It says which row, and how it ended. It is not
the outcome a behavior's row has: that one carries which case answered, which arms were passed and what
stood in for a dependency, and exists to be counted. Kept apart, there is no way for one to be counted
among a behavior's rows, so no measure needs a rule that leaves helpers out.

**Adequacy is asked of a behavior and of nothing else.** A helper is owed no rows, and rows of a helper
discharge nothing a behavior owes. A behavior's rows reach the helper's code through the call, and what
they leave uncovered there is a question about that behavior. A row written `<?>` about a helper is run
and reported as having no answer, and is no gap.

**A `partial` helper may be exampled.** A row is held to a budget whatever it applies, and a row that
spends it is reported at itself. A helper that is not shown to end is one an author has more reason to
pin down, not less.

**An attached file may example its own helpers**, as well as the module's. They join the module's names,
and a builder other rows rest on can be wrong.

**`with` is refused on a row about a helper (E1942).** It stands in for what a behavior depends on, and
a helper calls no behavior. What is written in it means nothing there, so resolution keeps where it is
and reads neither its name nor its value. The same goes for a row whose target is a value or reaches
nothing: what is wrong with it is the target.

**An answer is compared as the value it is.** A helper may answer with a tuple, a rational or an
optional, which no behavior does, and each is compared as the language compares it. An optional is kept
on both sides: `3` and `Some(3)` are one thing at a `?` field, where a value written on its own is
wrapped, and two things as a helper's answer. A helper that answers with a function is refused (E1943),
since functions are not compared.

**Values that hold nothing are told apart by their types.** The `None` of an `Option<String>` and the
`None` of an `Option<Int>` are the same to look at, and the program would refuse to compare the two. So
once a helper's answer is the value its row states, the row is asked a second question: whether each
part that holds nothing is of one type on both sides, by the type of the expression that wrote the value
and the type the application answers with. It is where some value could be of both, so an empty list of
a case matches an empty list of its sum, and empty lists of two sums that share a case match. This says
whether an answer is what a row states and is no equality: a list of `Red` and a list of `Blue` each
match a list of their sum and do not match one another, so it groups no values and names none as the
same. The question is apart from the comparison of values, which
every row shares, and a row about a behavior is not asked it: a backend that runs the behavior in its
own host holds the row there, by an equality of the two values, and an empty list is the empty list to
that equality.

**A row that is not run is refused for that alone.** Its target may be a value or name nothing, or it
may write another number of inputs than the target takes. What it writes stands at no position, so
nothing of it is typed. Typed anyway, an expression that needs its position to say its type was reported
in place of what is wrong with the row, and stopped the rows beside it.

This is of a module whose names resolve. A name in such a row is read as any other is, since a rename and
a search for references go by what the text names and not by what is run, and one that resolves to nothing
stops the module's rows as it does wherever it stands.

**What a module ships is worked out from the model.** The classes, and the record of what they copied
from other modules, start from the behaviors, the module's own definitions, its clauses and the entries
of the values it publishes. They were what is evaluated less the methods of the rows, which left behind
a recursive helper that only a row reached, taken on from another module, or declared by an attached
file.

## Rejected

**Compile a row to a behavior that calls the helper.** The behavior would need a signature the helper
does not have, would be one of the module's behaviors everywhere they are counted, and would have to be
taken out again of the report, the published names and the classes.

**Give a helper a signature and send it through a behavior's evaluation.** A behavior's inputs are
decoded and its answer is checked and matched at a boundary. A helper has no boundary, and may take a
function or answer with a tuple.

**Measure a helper as a behavior is measured.** Every branch of every helper would become work the
moment one row was written about it, which makes the first row the expensive one.

## Consequences

- `souther examples` says of each helper how many rows it has, how many hold and which do not. The
  JSON document has them under a module's `helpers`, an optional key of the schema it had.
- Naming one behavior shows no helper, since a row about a helper is a row of no behavior.
- The editor shows over a helper how many of its rows hold.
- A checked program handed to another backend carries no row about a helper.
- A class no longer records a copy that only its module's rows made, so a change to such a declaration
  does not ask for the module to be compiled again.
