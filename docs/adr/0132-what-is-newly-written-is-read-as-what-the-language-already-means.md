# ADR-0132: What is newly written is read as what the language already means

Status: Accepted. Revises ADR-0078 (and with it ADR-0011) on where an optional is made. Extends
ADR-0046 on what an attached file holds, and ADR-0072 on what a spread names. What ADR-0078 says of a
behavior's boundary stands.

## Context

Someone modelling a session lifecycle met four restrictions (issue #3397): a helper cannot call a
behavior, `Some` and `None` cannot be written as expressions, a spread takes a name only, and an
attached file cannot hold a `let` with parameters. Three of the four stood on a rule this compiler
enforced and not on something the language could not mean.

- An optional was made by giving a `?` field its value and nowhere else. A step for `List.filterMap`
  could not say that it drops an element without first reading an absence to pass on, so a model wrote
  `List.get(0, [ ])` for `None`. The rule kept a model from inventing absences, and the ones it stopped
  were written that way instead.
- A spread took a name. `Order { ...normalize(d), status = Submitted }` was written with a `let` above
  it that names nothing the author had a name for.
- An attached file could hold a value and not a helper. A builder that varies one field of a fixture
  had to stand in the model, where nothing of the model uses it, or be written out once per row.

Reading what an attached file is allowed to change turned up the opposite defect. A value an attached
file declared under the name of an injected behavior became that behavior's implementation, so a module
meant one thing compiled with its fixtures and another without them.

## Decision

**A new form is given its meaning by a form that has one.** Each of the three below reaches the passes
after the reading of it as something they already handle, so none of them has a rule of its own about it.

**`Some(e)` and `None` are expressions.** `Some(e)` elaborates to the node a value given to a `?` field
is wrapped in, and compiles to the same code. `None` takes the optional type its position states, and
where the position states none it is an optional of the bottom that an empty collection's element is
(ADR-0028), which a join or an application resolves by the rule that already resolves `[]`.

What is wrapped without being written is what was: a value given to a `?` field, and a branch of an `if`
or a `match` answering a value where the position states an optional type. The second was already so
under an annotation or a declared return, where ADR-0078 said only a field did it, and models compile
that rest on it; it is stated now and left as it is. It is not widened. `let f (n: Int): Option<Int> = n`
is a type mismatch: which optional a value was meant as is something its author can now write. `Some`
alone is no function (E1303), and no declaration takes either name, since a body writing it would mean
the built-in (E1019).

A behavior still neither takes nor answers an optional. ADR-0078 rests that on whose vocabulary an
absence is at a boundary, which has nothing to do with where a value of the type may be made.

**A spread is of any expression**, read as a `let` just outside the construction and a spread of the
name. So it is worked out once for each place it is written, in the order written, and also where every
field it would supply is written over. A name is spread as it is, with no binding made for it.

**An attached file may hold helpers.** They are ordinary helpers, held to the ordinary rules; there is no
smaller language for fixtures. They join the table the rows are read against and not the one the model
is read against, so the model cannot name them (E1626) and what they are changes no answer about the
model.

**An attached file implements no behavior.** A `let` in one that carries the name of a behavior is
refused as any name the module already declares is (E1906). The model alone decides what implements a
behavior, and compiling it with its examples or without them emits the same behaviors.

**A helper still does not call a behavior.** A behavior is what is replaced from outside and what a row
fakes, and a helper is expanded where it is called; a helper reaching one would hide a dependency its
caller has to declare. A helper that needs one takes the function as a parameter.

## Consequences

ADR-0078 expected that keeping `None` out of a helper would keep the business's own absences in a sum of
the model's. That is now advice and not a check. Where a result crosses a boundary it is still a check,
since no optional crosses one.

Questions about one definition of the model do not read the attached definitions, so an edit to a
fixture works out no body of the model again. Questions about the module as a whole read every
definition it holds and are worked out again.

A published helper's body and a published clause travel as source, and may now be written with these
forms, so `Backend.BOUNDARY_VERSION` moves 43 → 44. A compiler of 43 refuses such a jar for its number
instead of reporting a syntax error in a body its reader did not write.

Every model that compiled compiles to what it did, except one whose attached file supplied a behavior's
body. That one is refused, and the body belongs in the module.

## References

- Specification: `[#optional]`, `[#algebraic-types]`, `[#record-literal]`, `[#example-placement]`,
  `[#e1303]`, `[#e1626]`, `[#e1906]`
- ADR-0011, ADR-0028 (the bottom an empty collection holds), ADR-0046, ADR-0072, ADR-0075 (a published
  body travels as source), ADR-0078
