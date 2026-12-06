# ADR-0131: Generated names do not claim the source namespace

Status: Accepted. Supersedes ADR-0023: a behavior's class still takes the behavior's name with its
first letter capitalized, and it no longer shares a namespace with the module's data. Keeps
ADR-0057, ADR-0059, ADR-0081 and ADR-0115 as they stand; where one of them spells a generated
name, this ADR says where that name goes.

## Context

A behavior `admit` and a data `Admit` are two names in a Souther module. The JVM backend emitted
the behavior as the class `demo.Admit`, the name the data already has, and the pair was refused.
ADR-0023 took the refusal as rare: a verb and a noun are different words. They are not. English
writes many verbs and nouns alike (`order`, `transfer`, `request`, `record`), and a model that
names a behavior's result after the behavior is an ordinary model. A naming convention does not
remove the collision, and asking the author to rename a data so that a backend can spell a class
puts the backend's vocabulary into the model.

The behavior's class is one instance of a wider pattern. Every target builds names out of source
names and writes them into the scope the source's own names are in:

| Target | Names built from source names, beside the module's data |
|---|---|
| JVM | a behavior's class `Admit`, its output union `AdmitResult`, a bridge case `IntCase` |
| Go binding | `Admit`, `AdmitBound`, `BindAdmit`, `AdmitImplementation`, `New<T>`, `Decode<T>`, `<T>Decoder`, `<T>Case`, `<A>Or<B>` |
| Rust binding | a behavior's struct or trait `Admit`, `<T>Case`, `<A>Or<B>` |
| PHP binding | a behavior's class `Admit`, `Behaviors`, `Values`, `Injections`, `<Sum>Codec` |
| WIT, typed | a function's interface takes the types it names under their own names |
| WIT, JSON | a module's interface holds its behaviors beside the records `ended` and `invalid-answer` |
| TypeScript binding | a type per declaration beside `Bound`, `Supplied`, `load`, `FINGERPRINT`; `Line_2`, `ShopLine` |

Each such name is one the author can no longer declare: `data AdmitResult` beside `behavior admit`,
`data NewOrder` beside `data Order`. What happens on a collision differs by target. The JVM check
refuses the module. The Go binding refuses some pairs and leaves a behavior's types out for others.
The Rust and PHP bindings leave the behavior's type out and say nothing, and what depends on that
type goes with it.

Where a generated name is written with something the source cannot write, none of this happens.
`$Impl` and `$Enc` on the JVM, the `_b_` and `_t_` marks of the C ABI, Rust's value namespace for a
function beside a type of its name: no declaration has ever collided with one of them.

Other compilers and generators met the same problem, and the ones that revisited their answer
moved the same way. Java keeps `$` for mechanically generated names (its language specification, on identifiers) and Scala for
compiler-synthesized ones; GHC gives derived names a prefix "that no Haskell value could have";
Cap'n Proto names a method's implicit structs `method$Params`. Renaming only when two names meet
is what F# does for a module beside a type of its name, and its own RFC records the cost: what a
module is called depends on whether a type of that name exists, and adding one breaks callers.
Kotlin/Native's Objective-C export documents the same instability, and protobuf's Java generator
replaced its collision-dependent outer class name with a fixed one.

## Decision

A name a backend or a binding generates keeps to five conditions.

| Condition | What it requires |
|---|---|
| Identity | A generated thing's name is decided by the declaration it stands for and the part it plays, and by nothing else. |
| Non-interference | No generated name takes a name the source could declare. Which names an author may choose does not depend on what a backend generates. |
| Locality | Keeping names apart changes no module boundary, no visibility, no type's identity and no ownership. |
| Completeness | A binding generates everything its contract offers for a published declaration, or refuses and says why. It does not succeed with a part left out. |
| Stability | Adding, removing or reordering a declaration does not change the generated name of another. |

Stability follows from identity. Completeness does not follow from the others: a generator that
writes half of what is published can name that half well. It is an obligation of its own on the
generator. Both are written down because they are what a test can hold a generator to.

Non-interference is about names a generator invents. It does not promise that every source name
can be written in every target: a target's own identifier rules, and the rule that two names
differing only in case are not held together (below), still refuse a name, and the refusal is said
where that target is asked for.

**A name goes with what owns the thing it names.** A generated thing is placed by its owner, not by
which declaration happened to produce it:

| Generated thing | Owner |
|---|---|
| a behavior's interface or base class, its `Impl`, `Ensures`, `Fake` | the behavior |
| a behavior's anonymous output union | the behavior |
| a bridge case | the emitting module and the member type (ADR-0081) |
| a decoder, an encoder, compile-time evaluation | the type |
| values, helpers, module metadata | the module |

**How names are kept apart is each target's own.** What is common is the conditions, not the
directory layout.

On the JVM a module stays one package. A behavior becomes a member type of a generated holder
`$Behavior`, which the source cannot spell:

| Declaration | Java name | Binary name |
|---|---|---|
| `data Admit` | `demo.Admit` | `demo.Admit` |
| `behavior admit` | `demo.$Behavior.Admit` | `demo.$Behavior$Admit` |
| its output union | `Admit.Result` | `demo.$Behavior$Admit$Result` |
| its implementation, ensures, stand-in | not named from Java | `demo.$Behavior$Admit$Impl`, `…$Ensures`, `…$Fake` |
| a bridge case | named in a `switch` | under `demo.$Case`, spelled from the member type's whole identity |

Only what Java code names is a member type in the `InnerClasses` sense; the rest carry the owner in
their binary name and keep the visibility they have. A bridge case's name is derived from the
member's kind, module and name, with no counter and no hash, so members of one simple name from two
modules are two cases, and one member in two unions is still one case.

A sub-package (`demo.behavior.Admit`) was the first layout considered and is refused by locality:
Java gives a sub-package no access to its parent, so a behavior's implementation could no longer
reach a data its module does not expose, and a union's unexposed case could not join a sealed
interface in another package.

In the Go binding a behavior is a package of its own, in the Rust binding a module of its own, and
in the PHP binding a namespace of its own. The C ABI and the JSON representation already keep to
the conditions and do not change.

Giving each behavior and each type a Go package must not give each one a piece of the foreign
function boundary. What is required of that boundary is four things, and where cgo is written is
not one of them: no public package uses cgo; no type that comes of the C declarations is in a
public signature; dividing the public packages further adds no code that crosses the boundary;
and what crosses it depends on no public package. Whether cgo is in the internal package of each
module or in one internal package of its own is the Go generator's to choose, by what keeps the
generated code local and simple and quick to build.

**In a binding, what is generated for a module is under two segments the source cannot write.**
`behavior` and `data` are reserved words, so no module, type or behavior is called either, and a
package, module or namespace of that name beside a module's own types meets nothing the source
declares. Under them each owner has a place of its own, and what is inside it is named for the
part it plays, with a fixed word:

| Owner | Place, in Go's spelling | What is in it |
|---|---|---|
| a behavior | `shop/behavior/admit` | `Call`, `Bound`, `Bind`, `Result`; for one a host implements `Behavior`, `Implementation`, `Implement`, `Examples` |
| a declared type | `shop/data/declared/order` | `New`, `Decode`, `Decoder`, `Encode`; for a sum `Case`, `Which`, `From<Member>` |
| a type no declaration names (a union, a function type) | `shop/data/shape` | the type, spelled from its whole structure |
| the module's published values | `shop/data/values` | a reader for each |

The kinds of owner are kept in places of their own, so that a data called `Values` and the place
of the module's values are not one. Only what the contract offers for a declaration is written: a
behavior that binds nothing has no `Bound`. Rust and PHP have the same places as modules and
namespaces, and the same words in their own case.

A type's own members are the ones the source names: a field's reader. What the generator adds for
a type — constructing, decoding, encoding, telling a sum's case — is in the type's place and not
among its members, so no field's name is one the generator already took. What a binding needs of
a type for its own use is no public member either. Where a member the binding owns cannot be
moved, it begins with `_`: a Souther name begins with a character Unicode gives `XID_Start`, and
`_` is not one. A name that only ends in `__` is one the source can write and keeps nothing apart.

**A place owns a name, and not always the type.** In a binding a behavior's `Result` is the name
its output union has in the behavior's place; the type itself is the module's, one for each union
however many behaviors answer it and wherever else it is taken, as two behaviors of one module
answering `Owed | Settled` answer values of one type. Were each `Result` a type of its own, a value
one behavior answered could not be handed to another, and a union that came to be taken as a
parameter would change owner, against stability. On the JVM the union is a sealed
interface of the behavior's, which its cases implement; a binding keeps the identity the model has.

Go needs this said of every type. A package cannot import one that imports it, the cases of a sum
are an interface its members implement by a method only their own package can write, and declared
types may refer to each other in a cycle. So the types of a module are defined in one internal
package of the binding, and every public name is an alias of one of them: `shop.Order`, a case
type, a `Result`. A host cannot import the internal package, and reflection shows the internal
name (`%T` prints it), which is the cost.

**A type no declaration names is spelled from its structure, each part delimited.** Joining the
parts' names (`AOrBOrC`, `FnAAndBToInt`) gives one name to two structures: `A | BOrC` and
`AOrB | C`, `(AAndB) -> Int` and `(A, B) -> Int`. The spelling says each part's kind, module and
name and where it ends, with no counter and no hash, as a bridge case's does. It is long, and a
host seldom writes it: a behavior's output is its `Result`.

A segment a target's own rules do not take as it is — a Go package called `main` or `internal`, a
keyword of the target — is written by an escape that depends on that name alone, never on what
else is declared. A module whose own segment is `behavior` or `data` in another case meets the
generated one under the portability rule, and is refused where that binding is asked for.

What a binding had to keep names apart goes with this: refusing a behavior whose generated type
was another's name, and leaving a type out where it only added to what a host could do. What
holds a binding to completeness stays, since it is no question of names: whether the host language
can hold a value, whether a host can reach an operation, whether something generated is needed,
and writing a type only where something written holds a value of it.

WIT has no spelling a Souther name cannot produce, so the typed WIT interface keeps a generated
name from the model's by where it is and by how it starts, and never by spelling it oddly.

- Each behavior is an interface of its own, in a package of its module
  (`souther:typed-program-shop/admit`), and its one function has a fixed name, `call`. A type a
  caller reads on its own is an interface the same way, with `decode`. The module is the package's
  name and the behavior the interface's, so `shop.order` declaring `admit` is not `shop` declaring
  `orderAdmit`. In such an interface every name is the backend's: the function, what a refused call
  answers, and the types it uses, each under an alias made of the type's module and name
  (`m1-shop-t-order`, the number being how many words the module's name is).
- A module's types interface holds the model's types beside generated ones, so every name in it is
  marked by what it is, the model's own included: `t-` a declared type, `b-…-result` the union a
  behavior answers that nobody named, `m<n>-…` a type of another module. Marking only the generated
  ones would not do, since a declared type can be spelled as any of them; marking on a collision
  would make a name depend on what else is declared.

A record's fields, a variant's cases and a function's parameters are called what the model calls
them: nothing generated is named where they are. Two names of one scope that WIT writes as one
(`Doubled` and `doubled`, `with_vat` and `withVat`) are still refused, which is the target's own
rule about names and not a name the backend took.

The JSON component is laid out as the typed one is: a behavior is an interface of its own in a
package of its module (`souther:program-shop/admit`), with `call`, and a type a caller reads is
one with `decode`. The records of a call that ended are inside that interface, where no name of
the model's is, so a behavior may be called `ended`.

The TypeScript binding declares a type for each declaration at the top of a file that also declares
its own `Bound`, `Supplied`, `load` and `FINGERPRINT`. TypeScript reads `$` in an identifier and
Souther does not, so a type is called by its module and its name with `$` between
(`shop$Line`, `shop$order$Line`). The name is the type's alone: it does not change with what else
the model declares, and it is none of the binding's names or TypeScript's reserved words. A page
that wants `Line` writes `import { type shop$Line as Line }`.

**A name of the model's is not a file's name where the target does not need it to be.** A file
system and a build tool give a file's name meanings the model did not ask for: two names apart in
case alone are one file on some systems, and Cargo reads `lib.rs`, `mod.rs`, `main.rs` and `bin/`
as more than modules. The Rust binding writes every module inside `src/lib.rs`, where a module is
only what Rust says it is. Go and PHP tie a package or a class to its path, so there the name stays
a directory's, written with a hyphen where the tool would read it as more, and two names of one
directory apart in case alone are refused.

**Four questions about a name are kept apart.**

- *The source's namespace.* `admit` and `Admit` are two identifiers. A behavior and a data of one
  spelling are refused in the source, because `Admit(10)` would be a call and a construction at
  once; that is a rule of the language and no backend's.
- *A target's namespace.* The ABI decides each generated name, and two generated things with one
  name are a refusal said of the generated names.
- *The portability rule.* Two generated names that differ only in case, by the language's own
  fixed comparison, are not held together, so that what a module compiles to does not depend on the
  disk it is written to. The rule is no file system's table and does not claim that names it keeps
  apart are two files everywhere.
- *The output directory.* Whether a file about to be written is another's is asked of the
  directory itself, where it is written.

No new reserved word comes of this, and no rule on how a module, a data or a behavior may be
spelled.

## Alternatives

**Renaming only on collision** (`AdmitBehavior` when a `data Admit` exists). Refused by stability:
adding a data would rename a behavior's class under its Java callers. It is the answer F# and
Kotlin/Native document the cost of.

**A sub-package or sub-directory per kind on every target.** Uniform to describe, and wrong on the
JVM, where a package is an access boundary. The conditions are what is uniform.

**A naming convention** (verbs for behaviors, results for data). It does not remove the collision,
and it has the compiler prescribe the model's vocabulary.

**Reserving each keyword in every case as a module segment**, so that a generated `behavior`
directory meets no module. A reservation that grows with the keyword list, made for the generator's
sake; each binding instead refuses what it cannot place, where that binding is asked for.

**Nesting a bridge case under each behavior's union.** It would give one member a class per union
and undo what ADR-0081 shares.

## Consequences

`behavior admit` beside `data Admit` compiles, and so does `data AdmitResult` or `data IntCase`
beside the generated things those names used to meet. `behavior Admit` beside `data Admit` is still
refused, in the source.

Every Java caller's import of a behavior changes (`demo.Admit` to `demo.$Behavior.Admit`); the
simple name it writes in code does not. The Go, Rust and PHP bindings' public names for a behavior
change. Each boundary's version moves with its own change and no other: the JVM boundary version
and the bindings' published surfaces move, the C ABI and the JSON representation do not.

`JvmClassNames` shrinks to two questions, asked of every generated thing whatever its kind: whether
two of them with different identities come to one generated name, and whether two generated names
are one under the portability rule. Two behaviors that capitalize to one name are an instance of
the first, and a kind of generated thing added later is asked both without the check changing.

A generator is held to the conditions by tests that add declarations spelled like generated names
(`AdmitResult`, `IntCase`, `BindAdmit`, `NewOrder`, `Behaviors`) to a model and require the
published surface of everything else to stay as it was, and that reorder declarations and require
the same.

A host of the typed WIT interface names a declared type `t-order` where the model says `Order`, and
calls a behavior as `call` of the behavior's interface. That is the price of a target with one
spelling for every name, paid once with the version of the typed interfaces. A host of the JSON
component names `souther:program-shop/admit` and calls `call`, and a page written against a
TypeScript binding imports `shop$Line`; both change once.

## References

- Specification: `[#jvm-behavior]`, `[#jvm-anonymous-union]`, `[#bridge-case]`,
  `[#no-two-declarations-become-one-class]`, `[#a-spelling-answers-one-thing-where-a-value-is-written]`
- ADR-0023, ADR-0057, ADR-0059, ADR-0081, ADR-0115, ADR-0119
- The Java Language Specification, "Identifiers" and "The Form of a Binary"
- F# RFC FS-1019, "Implicitly add the Module suffix"
