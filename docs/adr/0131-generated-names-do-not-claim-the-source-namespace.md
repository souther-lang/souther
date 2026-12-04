# ADR-0131: Generated names do not claim the source namespace

Status: Accepted. Supersedes ADR-0023: a behavior's class still takes the behavior's name with its
first letter capitalized, and it no longer shares a namespace with the module's data. Keeps
ADR-0057, ADR-0059, ADR-0081 and ADR-0115 as they stand; where one of them spells a generated
name, this ADR says where that name goes. The JVM layout is decided here and is implemented after
this record; until it is, the compiler still refuses what ADR-0023 refuses.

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

In the Go binding a behavior is a package of its own, and the cgo boundary is one internal package
that knows no behavior and no domain type. In the Rust binding a behavior is a module of its own,
and in the PHP binding a namespace of its own. What a data's derived names become follows the same
ownership rule and is designed per binding, because who may construct a value and which package
may import which constrain it differently in each. The C ABI and the JSON representation already
keep to the conditions and do not change.

The typed WIT interface is left as it is, refusing a function and a type that come to one name.
WIT has no spelling a Souther name cannot produce. Three ways forward are on record and none is
chosen: keep the refusal; mark every function and every type; or give each behavior an interface of
its own, whose function has a fixed name and whose types arrive under marked aliases.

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

Until the typed WIT interface is revisited, a model with `admit` and `Admit` in one module compiles
for every target but that one.

## References

- Specification: `[#jvm-behavior]`, `[#jvm-anonymous-union]`, `[#bridge-case]`,
  `[#no-two-declarations-become-one-class]`, `[#a-spelling-answers-one-thing-where-a-value-is-written]`
- ADR-0023, ADR-0057, ADR-0059, ADR-0081, ADR-0115, ADR-0119
- The Java Language Specification, "Identifiers" and "The Form of a Binary"
- F# RFC FS-1019, "Implicitly add the Module suffix"
