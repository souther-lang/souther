# ADR-0131: Generated names do not claim the source namespace

Status: Accepted. Supersedes ADR-0023: a behavior's class still takes the behavior's name with its
first letter capitalized, and it no longer shares a namespace with the module's data. Keeps
ADR-0057, ADR-0059, ADR-0081 and ADR-0115 as they stand; where one of them spells a generated
name, this ADR says where that name goes. The JVM layout is implemented; the bindings and the
typed WIT interface are as the decision leaves them until each is taken up.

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
  apart are two files everywhere. A name written out as a path is a name in each directory on the
  way, and the rule is asked of every one of them: `shop.order` and `Shop.customer` are apart only
  in the case of `shop`.
- *The output directory.* Whether a file about to be written is another's is asked of the
  directory itself, where it is written.

**A name the target requires is not a name the generator chose.** Both can meet a name of the
source, and they are resolved differently, because only one of them is the generator's to move.

| What meets | How it is resolved |
|---|---|
| Two names of the source, on one target | The target refuses, or projects both by a fixed rule |
| A name of the source and a name the generator chose | The generator's name moves to a namespace the source cannot write |
| A name of the source and a name the target requires | The source's name is written by a fixed escape; the target's stays |
| A logical name and where it is physically written | The correspondence is removed where the target does not need it; where it does, the place is checked before it is written |

On the JVM the generator chose the four static factories of a data class (`decoder`, `jsonDecoder`,
`recordDecoder`, `encoder`), and they sat in the scope a record's accessors are in, so a field of
one of those names was two methods of one signature. They are the generator's to move and are
asked of a member class `$Codec`: `Order.$Codec.decoder()`. No factory is left on the data class as
a second way in, since one left there would be the same collision kept for compatibility.

The target requires other names. A record component may not be called what a no-argument method
of `Object` is called (JLS §8.10.1), and a package, a class and a method may not be called a word
Java keeps (§3.9), with a different list for each of the three. These are not the generator's, so
the source's name is the one written differently: `hashCode$`, `new$`, `record$`. The escape is a
function of the name and the place it stands in and is the ABI's, so the CLI, the annotation
processor and a compile against another project's classes agree. It is applied to the JVM's name
and nowhere else: the model, the JSON a value is carried as, a decoder's error path and every
diagnostic say the name as written. The frontend's refusal of a field called `hashCode` is
withdrawn with it; a rule of one target had become a rule of the language.

The name of a type and the name of an operation generated on it are two things, and only the
first is the source's name written for the target.

| What is named | What the name is made from |
|---|---|
| a type, a field | the source's name, and the target's rule for that place |
| building a value of a type | the operation, and the type's whole identity |
| encoding or decoding one | the operation, in a scope that is the type's (`$Codec`) |
| running a behavior | the operation (`apply`), in a scope that is the behavior's |

The factories on the base class of an injected behavior were the second row written as the first:
`Order(123)`, a method called what the type is called, in a scope that also holds `apply`, the
methods of `Object`, and the factory of every other type the behavior builds. A type called
`apply` made two methods of one descriptor, one called `hashCode` a method Java reads as
`Object`'s with another answer, and `sales.Order` beside `shipping.Order` two methods apart only
in what they return. A factory is now `$construct$Declared$sales$Order(123)`: the operation and
the identity, spelled as a bridge case spells a member. It stays a `protected` method of the
base, so who may build a value is as it was. A scope of its own (`base.$New.Order(...)`) was
considered and does not serve: a static member class is outside what `protected` confines, and
its methods would still meet `Object`'s and each other's.

Two things are left unescaped and said instead. Which characters a Java identifier holds is the
running JDK's answer, so a name outside them is written as it is, loads, and is one Java source
cannot name; the annotation processor, which writes through javac, asks for every class before it
writes any and reports the ones javac would not make, writing none. And a class called what a
package is called (`data Order` of `module demo` beside `module demo.Order`, JLS §7.1) is refused
as a rule of the JVM target: writing the class as `Order$` would make one declaration's name
depend on what else is compiled, which stability refuses. It is asked of the modules a compile
declares or reads, and the class path is asked by name whether it holds a class called what a
package of the module is called. A class path cannot be listed, and asking it after every type
measured as doubling a compile of 1,200 types against 27 entries, so a package of Java's own
there, and a module there that nothing reads, are outside what is asked.

A rule about names that are held together is asked wherever names come together, and there are
two such places: one compilation, and one output directory over several compiles. The rule of
case and the rule of a class and a package are both asked in both. In the directory they are
asked of the same classes — the ones being written and the ones another source is recorded as
having written and still has there — from the record the directory already keeps, so two
compiles into one directory do not arrive at what one compile of both sources would refuse, and
no class path is opened to find out.

Three things hold of such a rule in every place it is asked. It is asked of the names as they
are written, after the ABI has spelled them, since the rule is about the target: `shop.int` is
written under `shop/int$` and stands beside `shop.INT`. What it answers for a name is of the
names that are held and not of the order they came in or of what was asked before: once `shop`
and `Shop` are both held, a name under either is answered for, so nothing is kept between two
questions but the names. And a name read is the name asked for: a directory on the
class path answers for a class under the spelling the class has, as a jar does, whatever the
disk takes two spellings for.

The rule of a class and a package is not a limit of the class file: the JVM loads both. It is
kept in the check all the same, where every output meets it under ADR-0115, and a name Java
cannot write (`注文・明細`) is not: that one is refused only where javac is what makes the class.
The two differ in whom they reach. A class Java cannot name is unusable from Java by itself and
takes nothing from any other declaration, so the model that has it is whole for every reader
that is not Java source. A class called what a package is called takes away the Java name of
every class in that package, declarations of another module that did nothing to meet it; what
the JVM output promises of a module — that Java names its classes, which an injected behavior
needs to be implemented at all — stops holding for a module because of a name in another. That
is one declaration deciding what another's name comes to, which this ADR is against, and the
JVM output of such a program is not one the specification describes. So it is a program the JVM
output cannot be emitted for as specified, and ADR-0115's sentence covers it: the ceiling it
names is what the JVM output is specified to be, of which the class file's limits are the part
that was at hand when it was written. Telling outputs apart in what they accept would be the
reversal that ADR names its trigger for, and is not made here.

The output directory is the last row. A class file's path is the binary name and the JVM needs it
to be, so the correspondence stays and the place is checked: before the record of what was
written or any class is changed, each class is held to what the directory has there and to who is
recorded as having written it. The rule of names (two that differ only in case) and the disk's
answer (what is at this place) are asked apart, the first on every disk.

No new reserved word comes of this. One rule on spelling does, and it is a target's: on the JVM a
type and a module's package may not have one name.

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

Every Java caller of a codec changes as well (`Order.decoder()` to `Order.$Codec.decoder()`), and
a class built before the change does not link against one built after; the JVM boundary version
says so, and a module on the class path built under the earlier one is rebuilt. A field called
`hashCode`, `toString` or one of the six beside them compiles, and so does a module, a type or a
field called a word Java keeps. A compile into a directory that holds a class of another source,
or a class file no record names, is refused where it used to write over it.

These changes, with the bindings', are one release: the one after which what a generator needs is
no longer a limit on the vocabulary of a model. Two things are left for later and are recorded
here so that neither is taken for settled. The JSON component of the wasm target has no version of
its own, and what moving its interfaces costs a reader built against the earlier ones is not yet
designed. The native generator decides which symbols a binding needs by reading the text it
generated; it now reads names the source cannot write, and recording each symbol as it is emitted
would remove the reading.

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
- The Java Language Specification, "Identifiers" and "The Form of a Binary"; §3.9 "Keywords",
  §7.1 "Package Members", §8.10.1 "Record Components"
- F# RFC FS-1019, "Implicitly add the Module suffix"
