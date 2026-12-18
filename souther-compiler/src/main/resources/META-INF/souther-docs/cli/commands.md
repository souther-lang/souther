# The `souther` command

```
souther <command> [options] [args]
```

`souther help` lists the commands, and `souther help <command>` writes one command's arguments and
every option it takes. That listing is generated from the same table the compiler resolves an option
against, so it says what this build does rather than what a text was last edited to say.

<!-- souther-section: init -->
## init

```
souther init [<groupId>:<artifactId>] [-d|--dir <path>] [--build maven|gradle|none]
                                      [--model none|minimal|full] [--module <name>]
```

Writes a project, or adds Souther to one that is already there. Never interactive, and nothing
already written is overwritten — a second run finishes what a first one left, and says which files it
left alone.

Where there is no build file, a project is created and the coordinate is required: a group and an
artifact are a person's decision, and neither a directory name nor a git remote makes it. `--dir`
says where it goes, and defaults to the artifact.

```
$ souther init com.example:hello
    created  hello/pom.xml
    created  hello/.gitignore
    created  hello/src/main/souther/hello.sou
             module com.example.hello

    cd hello && mvn compile
```

`--build gradle` writes `settings.gradle.kts` and `build.gradle.kts` instead, and no wrapper: a
wrapper pins a Gradle version, and a version pinned when this compiler was released is one it can
never revisit. It says to run `gradle wrapper` first.

`--build none` is for a project with no Java build, one that reaches Souther through `souther compile
--target`. It writes the source and a `.souther-version` naming the Souther that ran it — the one
file that says which Souther the project's direct use requires, where there is no build file to say
it — and nothing else. There is no coordinate to give, and one written is refused: the project is the
directory, and its module is `--module` or the directory's name, a hyphen written as an underscore.
A directory whose name is not one a module can have is refused and asked for `--module`. An existing
`.souther-version` is left as it is. What it says to run next is `souther compile --target <target>`,
with no target named: which backends are installed is theirs to say, and this command knows none
besides the JVM.

Either build names the Souther that wrote it, once. The Maven one names it as the version of the
`souther-runtime` dependency, which the plugin reads as the Souther to compile with. The Gradle one
names it in the plugin's extension, which has no default, and the plugin adds the runtime at that
version itself:

```kotlin
souther {
    southerVersion = "0.5.0"
}
```

Adding to a Gradle build writes the same block at the end of the script. One that already applies the
plugin and does not say `southerVersion` is refused before anything is written, and told the block
to write: the model would not build without it, and writing it could override a version a convention
plugin gives. A script this command cannot read through — in Groovy, a `/` that is not a comment's,
which opens a string or divides according to what a parser says, or anywhere a string, a comment or a
brace that does not close — is refused too, with nothing written: where its blocks are is then not
something it can tell.

Where a `pom.xml` or a `build.gradle.kts` is already there, the coordinate is read out of it rather
than written on the line, `--build` is not read — the build that is there is the build — and what is
added is a source directory and the plugin declaration. The previous contents of the build file are
kept as `.orig` beside it: the build file itself under a second name, a hard link, so it is open
to exactly whom the build file was. An earlier `.orig` is never written over; the next goes to
`.2.orig`. The build file is edited before any other file is written, and only once the `.orig` is
there; where the file system makes no hard link, or the build file cannot be written over, nothing
in the project is written and `init` says why. What it says to run there is `mvn
test` — the build has whatever tests its author wrote, and a run of them is what says the model now
beside them compiles and breaks nothing. A project this command laid out has none of its own, so that
one is sent to `mvn compile`, which is where its `example` rows are checked.

The module header follows from the coordinate: the group and the artifact, with a hyphen written as
an underscore, so `com.acme:billing-service` writes `module com.acme.billing_service`. That name is
also the Java package the model generates into, and the source is named after its last segment —
`src/main/souther/billing_service.sou`. `--module` writes another.

`--model` says how much of a model to start with, and defaults to `full` where a project is created
and `none` where one is added to. `none` is the module header; `minimal` adds one `data` with an
`invariant`; `full` is a model that uses `data`, `invariant`, `behavior`, `constructs` and `guard`,
with the `example` rows covering it below the behavior in the same file — so that the compile checks
them and `souther examples` answers on the first run. One file either way: `examples for` puts the
rows in a file of their own, and that is a move to make once there are more rows than the model reads
beside.

<!-- souther-section: compile -->
## compile

```
souther compile <file.sou>... -d|--dir <outdir> [-cp|--class-path <path>]
                              [--adequacy off|witness|all] [--warnings report|error]
```

Type-checks the given files together, resolving imports across them, and writes `.class` files
under `-d`. `-cp` (`--class-path`) points at modules another project compiled. `--adequacy`
additionally warns about what the `example` rows do not cover; it defaults to `off`, and `souther
examples` asks the same question as a report. It says how much to measure and nothing else.
`witness` reads what the rows already ran; `all` adds what the arms and the lines a fork drew take a
second run to find out. What a gap is does not depend on the word: every obligation the account
derives is one, and no caller chooses which.

A class a source on the line wrote into `-d` before and no longer writes — a type removed, a module
renamed — is deleted, and printed as `removed <path>`. What was written is kept in
`<outdir>/.souther-generated` (in the working directory when there is no `-d`), under the source that
wrote it, so a source not on this line keeps its
classes, and a file the record does not name, or one something else wrote over since, is left as it
is. A class that is to be deleted and cannot be read or deleted fails the compile, and the next
compile tries again. When `-cp` names `<outdir>` as well, the classes this compile replaces there
are not on the class path, so a source cannot import a module the compile is about to delete; a
module another source wrote there can still be imported. A directory written before there was a record keeps the classes it already held; delete them
once by hand.

A class is written only where `-d` holds nothing, a class a source on the line wrote before, or a
file with exactly the bytes about to be written. A compile that would write over a class a source
not on the line wrote, or over a file the record does not name — one javac wrote, say — is refused
before any class or the record is changed, and so is one whose class, or a directory the class is
under, differs only in case from that of a class a source not on the line wrote, on every file
system. To move a class from one source to another, put both sources on the line; otherwise delete
the class file or write to another directory. A source that respells its own class in another case
has the class under the new spelling and no other. A module renamed only in the case of its name is
different where the file system ignores case: the directory is there under the old spelling and may
hold what other tools wrote, so the compile is refused and the directory is not renamed: write to
another directory, or build clean with the tool the directory belongs to. A class is not written
beside a package of its name either: with `demo/Order/Parcel.class` there from another source,
`demo/Order.class` is refused, and the other way round, since Java source then names nothing in the
package. Leave `.souther-generated` out of a jar made from the directory: it names the sources
by their absolute paths.

`--warnings error` refuses the build that warned: nothing is written and the exit code is non-zero.
It gates every warning and not only the adequacy ones, so a build that wants to fail on coverage
alone wants `souther examples --strict`, which refuses coverage findings and the behaviors it left
unmeasured.
`compile --adequacy all --warnings error` and `examples --strict` refuse the same coverage findings.
The default is `report`, which prints them and writes the classes.

```
souther compile --target <target> <target-arguments>...
```

`--target` compiles for something other than the JVM. Written first, it chooses which grammar the rest
of the line is read in: `jvm` is built in and is what a line without `--target` means, so `souther
compile --target jvm -d classes m.sou` is `souther compile -d classes m.sou`. Any other target is an
installed backend, and from the target's name on the line is the backend's, verbatim. This command
reads none of it, `--help` included: `souther compile --target wasm --help` is the wasm backend
asking itself what it takes. Written anywhere but first, `--target` is an option `compile` does not
have.

A backend is a jar, or a link to one, in `$SOUTHER_HOME/backends` — `~/.souther/backends`
where `SOUTHER_HOME` is not set — or in the directory a package manager's launcher names with
`-Dsouther.backends`, searched in that order. It says what it is in
`META-INF/souther/backend.properties`, which has two keys and no others: `name`, the target it answers
to, and `souther.version`, the Souther it was built against. This command chooses the jar whose pair
is this Souther's, so jars for several versions can stand side by side; two of one pair in a directory
are refused. The first directory that holds the pair decides, so a development build in
`$SOUTHER_HOME` stands in for a packaged one of the same pair. A jar built against another Souther is
not this one's backend wherever it stands, so it hides nothing further down the list. Which backend
release that jar is has no part in the choice.

Where no directory holds the pair, the backend is fetched from Maven Central into the first directory,
as `souther backend fetch` does, and then run; a jar for the target built against another Souther is
left where it is, and the fetched one stands beside it. Fetching is said
on standard error. `SOUTHER_BACKEND_OFFLINE`, set to anything but the empty string, tells a compile to fetch nothing; it is
not an option, since from the target's name on the line is the backend's. It reaches this command's
fetching and nothing else, so a backend that fetches tools of its own when it runs does so as before.

The backend runs in this command's JVM. Its jar holds the backend's own classes and one provider of
`souther.compiler.command.TargetCommand`, named in `META-INF/services` the way a `ServiceLoader`
finds one; the compiler it reads the program with is this Souther's, also where the jar holds classes
of a compiler. A backend is that one jar: what it uses is in it or is this Souther's, so a jar whose
manifest names a `Class-Path` is refused. Its arguments, working directory, environment and standard
streams are the command's own, and the exit status is what the backend answers. A target that is
neither installed nor fetched is refused with exit status 2, naming each directory searched and what
it held, and what Maven Central answered. Two jars of one pair, a jar that is not a backend, a jar
that does not provide exactly one such command of its own, a jar whose command cannot be loaded —
a class it needs is in neither the jar nor this Souther, or it was compiled for a newer Java — and a
link to a jar that is not there are refused with exit status 2 too, and nothing is fetched in their
place. Nothing runs before either.

<!-- souther-section: backend -->
## backend

```
souther backend fetch <target>
```

Fetches the newest release of the target's backend that was built against this Souther from Maven
Central, and compiles nothing. It is for a machine that will not reach the network when it compiles,
and for taking a release newer than the one fetched before. Which releases there are is read from the
artifact's `maven-metadata.xml`, and the Souther each was built against from its pom's
`souther.version`, or the parent pom's where the pom does not state it. Which release is newest is the
backend's own numbering, and plays no part in which Souther a release is for. A release whose pom is
missing or does not say what it was built against is passed over, and named where nothing else was
found.

The jar is written to `$SOUTHER_HOME/backends`, or `~/.souther/backends`, as `<target>-<version>.jar`,
and where it came from is written beside it. A fetch replaces only what an earlier fetch wrote under
that name, and a release fetched before and still in place is not fetched again. A jar under that
name that no fetch wrote, or one for the pair under any other name, was put there by hand, and the
fetch is refused before anything is downloaded. The jar is written under another name first, held to
its descriptor, and moved into place in one step, so a fetch that stops part way leaves nothing that
is read as a backend. Two runs fetching into one directory take turns. The metadata and each pom have
a minute to arrive; a jar has a minute for its answer to begin, and is then given as long as it
takes, ending only where nothing more has arrived for half a minute.

The jar is what Maven Central serves over HTTPS, with no checksum or key to hold it to: a backend is
released after the Souther it is built against, so nothing about it is known to this one. The proxy is
the one Java's `https.proxyHost` names, and `HTTPS_PROXY` where that is not set, except for a host
`NO_PROXY` names. `-Dsouther.repository=<url>` fetches from another Maven repository in Central's
layout, and is what the messages name in Central's place; it is reached over HTTPS, or over plain HTTP
on this machine's loopback address, and a redirect is followed only to an address reached the same
way. A target Maven Central does not
release, `jvm` among them, is refused with exit status 2, as is a fetch that finds no release built
against this Souther or cannot reach the repository, which is named with what it answered. This
command is not held to `.souther-version`: what it fetches is for the Souther that runs it.

<!-- souther-section: project-version -->
## .souther-version

A file of this name holds one line: an exact Souther version, compared as text, with no range and no
alias. It says which Souther a project's direct use of this command line requires, and chooses none:
under one naming another version, `compile` (whatever its target), `run`, `fmt`, `examples` and
`query` are refused with both versions named, and exit status 2. The file is looked for from the working directory
upwards, and the nearest one wins. `init`, `backend`, `doc`, `api`, `japi`, `tooling`, `help` and `version` are
not held to it, nor are `lsp` and `mcp` for now, since an editor or an agent starts those and a
refusal at start-up would show its reader nothing. A `--help` or `--version` this command line reads
is answered before the file is. One written after an installed target's name is the backend's and is
not read here, so a line that delegates is held to the file first, as any other `compile` is.

A file that does not hold exactly one version on one line is refused as it stands, and so is one that
cannot be read: whitespace around the version, a blank line after it, or a directory of that name is
said so and not read as the version it resembles. A line ending is not part of the version.

A Maven or Gradle build does not read the file: its build file decides which Souther it runs, and
`souther init --build maven|gradle` writes none. One a Java project keeps constrains direct use of
this command line and nothing else.

<!-- souther-section: run -->
## run

```
souther run <file.sou> [-cp|--class-path <path>] [--behavior <name>] [--input <json>]
```

Applies one behavior of one file to JSON input and prints the JSON result. A file that imports
another user module runs against `-cp`, the same class path `compile` takes — compile that module
first and name where its classes went. The `--input` encoding depends on the behavior's arity and is
easy to get wrong — see {{doc:cli/run}}.

<!-- souther-section: fmt -->
## fmt

```
souther fmt <file.sou>... [-w|--write] [--check]
```

Prints the canonical form to stdout, rewrites in place with `-w`, or exits non-zero on a file that
is not formatted with `--check`.

`-w` writes the new text beside the file and moves it into place in one step, so a run that stops
leaves the file as it was or wholly rewritten. The new file is given the old one's owner, group and
permissions, or its owner and ACL on Windows, before anything is written into it; a file whose owner
or group this run cannot give, such as one another user owns, is left as it was, and the reason is
printed. What is carried is the access Java reads: an ACL kept beside POSIX permissions on macOS or
Linux is not carried, and a file whose access Java reads none of is left as it was.

`--check` prints each file it rejects as the rules it differs by: a line naming the rule, the place
in your own source, and the two answers — what the canonical form does there and what your file
does.

```
m.sou:5:11: a construct written down the page breaks at every place it settles
    the canonical form: one line ends here; this source: no line ends here
```

A rule and not a diff. A diff says which characters moved and cannot say why any of them did, so a
reader who wants to write the canonical form rather than have it written for them had to work the
rule out from the characters. The canonical form is still what the verdict is taken against, so
nothing has to be formatted a second time locally to read the report. A file already in canonical
form is not mentioned.

Where a difference is one no rule accounts for yet, the report says so and shows the rest as a
unified diff. A list that named what it can and stopped would read as a file with these differences
and no others.

Every rule a line can name is written down under "The words the report uses" below, and read on its
own with `souther doc cli/commands/fmt-report-vocabulary`.

### What the canonical form is

The formatter derives the layout rather than keeping yours. Two of the things you wrote are
structure and not layout, and it keeps those: where a paragraph break is, and what a comment was
written about. Everything else is derived. So there is one form per program taken with those two —
write the same program with the same paragraphs and the same comments and the same text comes back,
however differently the rest of it was laid out.

These are the rules it derives it by, so that what the tool will write can be read here rather than
reconstructed from having run it.

Lines are at most 100 columns and a nesting level is 4 spaces. A line longer than 100 columns is one
whose content holds nowhere to break — a long string, a comment, a single long name, a nesting deep
enough that the indent takes the width. That is not an exemption for some constructs: everything
that has a boundary to break at breaks at it, and a 130-column `unreachable` message survives only
because a string literal has none.

A column is a column on the screen and not a character. A character East Asian Width calls wide or
fullwidth — every CJK ideograph, kana and hangul syllable, and the fullwidth forms — is two columns,
every other character is one, and a tab advances to the next column that is a multiple of 8. So a
name written in Japanese takes twice the width its characters suggest, and a line of them fits half
as many. This is a convention the formatter states rather than a reading of your terminal: the
canonical form of a file has to be the same file whatever it is being looked at in.

Where a blank line goes is yours; how big it is is not. Between two top-level items, and between two
steps of a block, one blank line comes back as one and three come back as one, and none stays none —
so a run of related one-line declarations stays a run and a body written as paragraphs keeps them.
Two places are the file's rather than yours and get a blank line whatever you wrote: under the header
a file opens with — a `module` or an `examples for` — and under the last import. Nothing else is
kept: a blank line inside a construct, between the fields of a `data` or the arms of a `match`, is
not a paragraph break and does not survive.

A `data` product body writes each field on a line of its own, opening the line with the `{` for the
first and with a `,` for the rest, and closing with a `}` at the body's own indent. It is written
that way whenever it has a field, whether or not it would fit on one line; a body with no fields is
`{}`.

```
data Employee =
    { id: EmployeeId
    , rank: Rank
    }
```

Everything else written between brackets — a record literal, an argument list, a type argument list,
a tuple, a list literal, the names in `exposing` and `import` — fits or breaks as one thing: written
on one line where it fits and one member to a line where it does not, each line but the last ending
with its `,`. No trailing `,` is written before the closing bracket in either case. A behavior's
parameter list is the exception and is laid out with the signature holding it, below.

```
let e = Employee { id = EmployeeId("e-1"), rank = Staff }

let wide =
    Employee {
        id = EmployeeId("an-identifier-long-enough-that-the-literal-does-not-fit-on-one-line"),
        rank = Staff
    }
```

So the two conventions are the constructs' and not the file's: a `data` body opens its lines with
the comma and everything else closes them with it.

A behavior signature lays its inputs and its output out together, so neither is decided on its own.
Where the whole signature fits, it is one line. Where it does not, the parameter list breaks first —
one parameter to a line, with the `)` opening the line the output is written on — and the output
union breaks only where it still does not fit that line. A parameter list short enough for a line of
its own is therefore written down the page anyway when what follows the arrow leaves it no room:
inputs give way before the output, so that a signature keeps its three parts whole for as long as it
can rather than leaving the first member of a union on the signature line beside the arrow.

```
behavior fits : (a: A, b: B) -> X | Y

behavior preApprove : (
    request: AwaitingPreApproval,
    approverId: EmployeeId
) -> PreApproved | NotAuthorized

behavior judge : (
    code: Code
) -> AcceptedByTheUnderwriter
    | RefusedByTheUnderwriter
    | DeferredForManualReview
    | EscalatedToTheManager
```

A `guard` reads the same way and gives way in the same order. Where it fits, it is one line. Where
it does not, the `else` opens a line under it — the departure is what the guard is for, and left to
the condition's own breaking it ends up at the end of whichever continuation line the last conjunct
took. The condition breaks after that, and only where it does not fit the line the `guard` left it.

```
    guard List.length(rows) >= 1 else NoRows

    guard List.allDistinctBy(x -> x, rows) && List.length(rows) >= 1 && Foo.baaaaaaaar(rows)
        else NoRows

    guard List.allDistinctBy(x -> x, rows)
        && List.length(rows) >= 1
        && List.length(rows) < 100
        && Foo.bar(rows)
        else NoRows
```

A `guard` whose departures are named clauses is written the other way round, because there is no one
departure to break off: the `else` ends the guard's own line and the clauses go under it.

```
    guard Lines(rows) as items else
        | nonEmpty -> NoRows
        | unique -> DuplicateProduct
```

An `example` and a `fake` are decision tables, and their rows are read against each other: which
input differs between two rows is what writing them one under the other is for. So the connectors of
a table's rows are written at one column — the `:` and the `->` of an `example`, the `->` of a
`fake` — with the shorter rows padded out to the widest. Adding a row rewrites the table where the
new one is the widest, which is the diff a table asks for. Whatever the author lined up by hand is
derived again like everything else, and a row too long for one line is written down the page and
takes no part in the columns. The padding is measured in columns on the screen, so a table whose
descriptions are Japanese lines up on a screen rather than on a character count, and it is written
as spaces — a tab reaches a column too, and what a source wrote there is the rule about what goes
between two tokens' to say rather than the column's.

```
example priceOfTheFirstGlass
    | "off peak, no coupon" : (OffPeak, NoCoupon)     -> Price(490)
    | "happy hour"          : (HappyHour, NoCoupon)   -> Price(290)
    | "with a coupon"       : (OffPeak, WithCoupon)   -> Price(100)
```

A comment keeps what it was written about. On the line of the code it follows it stays there; on a
line of its own it goes above what follows it, unless a blank line separates it from that and none
separates it from the code above, in which case it stays under that code. A comment with nothing
after it closes whatever holds it.

<!-- souther-section: fmt-report-vocabulary -->
### The words the report uses

`--check` writes its own words, and a reader who wants to know what one of them means has nowhere to
look it up unless it is written down. A diagnostic carries a code and a code names a section; a line
of this report carries neither, so its vocabulary is fixed here. These are all of the rules a line
can name, and nothing else is one.

Which tokens are written. Asked first, because which tokens there are settles what boundaries the
rest of the rules are about:

- a comma-separated run is written without a comma after its last member — the two answers quote the
  comma and the nothing that stands where it would.
- a match writes every arm with its bar — including the first, which a source may leave off.
- a definition writes its parameters to the left of the `=` — rather than as a lambda to the right
  of it.

What stands between two tokens the same line holds:

- what goes between two tokens on a line — one space, or none. The two answers quote the characters,
  so a source that wrote a line break where neither text ends a line reads it back as `\n`. At a
  table's column this answers about the separator and the column rule about the padding after it,
  so what is written there is this rule's until the separator is what the canonical form has —
  a tab, or no space at all, is quoted here rather than reported as a column the row missed.

Whether a construct is written down the page at all. The two answers are `on one line` and `down the
page`, and which rule is named is which one decided the form:

- a construct whose line would exceed the width breaks — named only where the width decided it.
- a construct written down the page writes its members one to a line — the construct holds something
  that cannot share a line with what follows it, so no width would have kept it whole.
- a bracket of a construct written down the page takes a line of its own — the same, for the bracket
  rather than the members.
- nothing shares a comment's line — a comment ends the line it is on, which is why a construct
  holding one is never written flat.

The last three of those answer about one boundary as well as about the whole construct, and the two
answers say which they are about. `on one line` against `down the page` is the construct: the two
texts write it in different forms. `one line ends here` against `no line ends here` is one of the
boundaries under it, asked where the forms agree and a single place does not.

Where a construct written down the page breaks. Both texts write it down the page and the source ran
one of its places together; the line stands at that place, and the two answers say whether a line
ends there:

- a construct written down the page breaks at every place it settles — some of its places were run
  together, whatever put the construct down the page.
- a group written down the page ends one line where it breaks — the same place, asked about how many
  lines end at it rather than whether one does.

How far in a line begins. The two answers are columns:

- one level deeper is one indent further in — a step, and not a column the rule never states.
- a line the file holds begins at column zero — the outermost level, which has no level outside it
  to be measured from.

Where a table's rows line up. An `example` and a `fake` write the connectors of every row at one
column, and the two answers are columns:

- the rows of a table of examples write their : at one column — the description was padded out to
  the widest one in the table, or was not.
- the rows of a table of examples write their -> at one column — the same, for the input.
- the rows of a table of fakes write their -> at one column — a `fake` has the one column, since its
  rows have no description.

The column a row is said to be at is where the padding it wrote carries it, with the rest of the
line as the canonical form has it. So a table lined up correctly and indented one column too deep is
told about its indentation and nothing else, rather than about every row.

What separates one thing from another, and what ends:

- a blank line stands where the author wrote one, and under a header — how many, as lines.
- a line ends where what is written on it does — nothing stands after it.
- a file ends with one newline.

Comments:

- a comment at the end of a line is written one space after the code.
- a comment on a line of its own is written above the line it owns.
- a comment is carried by the construct it was written against — this one answers with where the
  comment goes rather than with what stands there.

A rule is named where a source departs from it, so a rule missing from a report is one the file
already writes. What no rule here accounts for is not left out: the report says so and shows it as a
diff.

<!-- souther-section: examples -->
## examples

```
souther examples <file.sou>... [-cp|--class-path <path>] [--module <name>]
                               [--behavior <name>] [--generate] [--strict] [--to-the-end]
```

Reports how well the `example` rows cover the model — which partitions, boundaries and branch arms
no row reaches. `--generate` prints commented rows for what nothing covers, the points of a border
among them, and `--strict` exits non-zero on a gap the report names.

A behavior is left unmeasured where measuring it as written stops at a figure of the compiler's own
in a condition this compiler can say how to change: what is past the figure would not be measured
however long the run went on. The report says the figure and what to declare as a behavior, and
every other behavior is measured. `--strict` exits non-zero on one left so, since
nobody looked at what its rows cover. `--to-the-end` measures it as it is written.

`--generate` also offers rows that try the inputs of the rows of called behaviors in their callers.
These owe nothing: the header counts them apart as optional rows and a comment over each says
`suggested input; no uncovered obligation`. The optional rows need not be completed for the model to
be adequately covered. Whether it is is the adequacy verdict's to say, not the number of generated
rows: a model can owe something that no row could be generated for, and one reported `undetermined`
is not settled by an empty block.

There is no `--adequacy` here. This command's whole output is the report, so everything is measured
and there is nothing for `off`, `witness` or `all` to choose; and what the report marks as a gap is
every obligation the account derives, which no caller chooses either. `--strict` decides an exit
status and nothing else — the report a reader is given is the same whether or not it was written.

A generated row leaves the answer as `<?>`, and where the behavior carries an `ensures`, part of that
answer is already written down. So the clauses are quoted over the rows of the behavior they are
written on, in the author's own words, cut out of the source. They are quoted whether or not this
compiler could make a rule of them, which is all the heading claims: these are the words in the
declaration.

This is the command worth running on a model you believe is finished. It names gaps that reading
the rows does not reveal.

The report closes with two answers, and they are different questions. `measurement` says how much of
itself the measuring could make; `adequacy` says whether what it measured is covered. It is
`satisfied` where every measure that was asked for, and applies, came to an answer and none of them
found a gap; `not satisfied` (`not_satisfied` in the JSON) where one found a gap; and `undetermined`
where nothing that could find a gap was asked about, or one of those measures could not be made. A
measure that does not apply — the arms of a `>->` composition, which has none of its own — is neither
asked nor missing, and does not hold the answer open. `--strict`
refuses `not_satisfied`, which is the same set of findings `compile --adequacy
all --warnings error` refuses, and a behavior left unmeasured for its author to change, which that
compile measures. It decides the exit status and no more: the report is the
same whether or not it was written.

`undetermined` is not, by itself, evidence that the model is inadequate. It means at least one
measure that was asked for could not reach a conclusion, or was not made. For a rewrite, the
compiler may have neither found a row that tells it apart nor proved there is none; for a point,
it may not know whether a row is required; a rule it could not read leaves what depends on it open.
A search that stopped at a figure of the compiler's own has not looked past it. That a row may exist
is not that one does, and an empty `--generate` does not show that no further row is needed. Exit
status 0 under `--strict` means no gap was established, not that every measure was completed.

The report prints more findings than a build refuses over, and says which is which. A line under `!`
is one of them; a line under `·` is something measured and named and not gated on — a class no row is
in, a position the model divides no way. The two read alike and are a sentence apart: `no row uses
`C`` is refused over and `no row is in `C`` is not, and writing a row for `C` closes both. The count
under `adequacy` is how many are marked. In the JSON each behavior carries `findings`, where every
one of them says its `kind` and what a build does about it under `disposition` — `refused`,
`reported`, or `undecided` where the measure behind it came to no answer.

`adequacy` does not say whether the rows hold. A row that does not hold is an error the command
exits non-zero on, `--strict` or not, and what it reached before it stopped it reached: the arms,
classes, points and rules it got to count as met. The report says both. Under the verdict it lists
the rows that do not hold and where each stopped — the behavior answering otherwise, or earlier, an
input or an expectation that could not be built. Where such rows are all that covers something
counted as met, that line is marked `~` under its measure with the rows named: the count has it
only through them. Correcting only the answer a row states leaves where it goes as it was, so a mark
is what the rows contribute and not always what fixing them costs. Something another row covers as
well is not marked, and that other row need not be one that holds: a row waiting for its answer
counts. The last line says how many are marked, which is the one sign a report narrowed with
`--behavior` gives that a row of a behavior it does not show is all that covers something it does.
In the JSON each behavior carries `rowsThatDoNotHold`, each row with its `failedAt`, and an
obligation covered only by such rows carries `onlyWitnessedBy`.

A number only a run works out, such as a sum over a list, has no rule saying where the input stands
for the run to come to a point, so the compiler writes candidate rows, runs each and reads what the
run came to. The candidates are the containers the comparison names each holding the same number
of elements from 0 to 6, and the whole numbers it names outside a container all at one of
{0, 1, -1, 2}. A comparison that names no container has no sizes among its candidates, and one
that names no such number has no values; the report says which of these the point was tried at.
A comparison that names neither has no candidate, and the report says that none was composed.

The candidates themselves do not choose the values of a container's elements. They are what the
declarations make of that many: a candidate list repeats one representative element unless the
declarations require its elements to be distinct. With a `Points` newtype of `Int` whose lowest
value is 0, every candidate list sums to 0.

Where no candidate reaches the point, rows beside the ones that ran are made and run: a list with
another element put in it, an element changed for a value a row of the module ran the element's
type with, a whole number moved by one. The rows whose run came out nearest the point are looked
beside first. So a total of 20 over `Points` of 0 to 12 is reached by a list of two elements unlike
the candidates, where the module has a row with a `Points(10)` in it. How many such rows are made
for one point is a figure of the compiler's, and a point that reached it says so.

When nothing reaches the point, the report names this population, and a longer list, elements of
other values or elements unlike one another may still reach it. That nothing reached a point does
not make it unreachable. If it is reachable, a row written by hand with such elements settles it;
if it is not, what settles it is proving that from the model's declarations. Running the same
search again does neither.

A position nothing the behavior states reads — not its body and not a clause of it — is owed no row
at any of its classes, since a row at one of them gives the answer a row at any other gives. Its
classes stay in the count, and a `·` line says why none of them is asked for; in the JSON the
position's `use` is `not_read`. A value the body reads without deciding anything on it, such as one
copied into the answer, is read, and each of its classes is owed a row. So is a position whose
reading this compiler could not settle.

How many rows are waiting for a `let` is reported and never gated on:
waiting is the normal state of a model being written, and an injected behavior's recorded row is the
record of what that behavior owes.

<!-- souther-section: query -->
## query

```
souther query calls <file.sou>... [-cp|--class-path <path>] [--module <name>] [--behavior <name>]
```

Answers one question about the model as a JSON document on the output, for a tool to read. Nothing
else is written there: diagnostics go to the error stream, and a model with an error is answered
nothing and exits non-zero. No row is run and nothing is measured, so a model with no `example` is
answered the same.

`calls` is the question it answers: for each behavior, which behaviors its `let` calls, in what
order, and under which of its own choices. The answer is a structure of five kinds of node —
`sequence`, `choice`, `call`, `answer` and `undetermined` — that a tool folds: adding along a
`sequence` and taking the largest across a `choice` gives an upper bound on the number of calls a
run makes, or on the total of whatever cost the tool gives each call.

What the structure promises is one-sided. The calls a run makes are the start of a sequence the
structure spells, so a total over it is an upper bound where no cost is negative. A sequence it
spells may be one no run makes, so the bound may not be met, and what every run calls cannot be read
off it. A `call` is a call this body makes and is not opened: what an implemented behavior calls in
turn is that behavior's own entry. An `undetermined` node is calls the compiler does not place — a
function that calls a behavior, handed to `List.map` or held in a list that is handed to a helper —
and a tool has no bound through one unless it supplies its own.

`--module` and `--behavior` narrow what is answered for, and a name that names nothing is refused.
The document carries `schemaVersion`; its schema ships beside the compiler as
`souther/calls-schema-1.json`. `souther doc query-calls` has the whole of what the document means.

<!-- souther-section: doc -->
## doc

```
souther doc [<anchor> | <error-code> | <set>/<topic>[/<section>] | --search <term> [--limit <n>]]
```

The language specification and the documentation bundled libraries ship. With no argument it lists
every section and topic as `name<TAB>title`. A shipped file that names parts of itself — by writing
`<!-- souther-section: name -->` above a heading — has each of them listed and read as
`<set>/<topic>/<name>`; one that names none is read whole. New to Souther? Read
{{doc:cli/start-here}}.

Every diagnostic code the compiler prints is the name of the section explaining it, in either case:
the `E2011` in a banner is {{doc:E2011}}. Nothing else has to be read off the banner for the
lookup to work.

A search asks three things in turn and stops at the first that answers. Whether the term is a name,
in which case that one document is the answer — the hyphens of a name are its spelling, so
`an-optional-does-not-stand-in-a-boundary` and `an optional does not stand in a boundary` are the
same question, and so is a diagnostic code. Whether the documents say the term as it stands, which
lists them. Whether they say its words, which lists them by how many of the words each one says.

<!-- souther-section: api -->
## api

```
souther api [<Module> | <Module>.<name> | --source <Module> | --search <term>]
```

The standard library's published surface with the signatures the type checker resolved. With no
argument it prints everything, which for a library this size is the fastest way to see it.
`--source` prints a module's own source with its design comments.

<!-- souther-section: japi -->
## japi

```
souther japi <class-or-package>[#<member>] [-cp|--class-path <path>]
```

A dependency's public API, read from its class files without loading them, with javadoc taken from
the `-sources.jar` beside the jar. This is the answer to "what does this library actually offer"
without disassembling anything.

A class name answers with every published member; `Class#member` answers with one of them, which is
what a class carrying sixteen overloads of the same name is worth asking. A compile-time constant is
printed with its value, since the value is what the declaration says.

```
souther japi net.unit8.raoh.Result#map2
```

<!-- souther-section: mcp -->
## mcp

```
souther mcp
```

Serves the `doc`, `api` and `japi` answers over the Model Context Protocol on stdio, for agent
harnesses that take tools rather than shell commands. The tools are `doc_search`, `doc_read`,
`stdlib_api`, `stdlib_api_search`, `stdlib_api_source` and `jar_api`.

Each tool publishes a capability rather than one spelling of an argument vector, because a client
here has no prompt to fall back to. `doc_read` with no `name` is the listing `souther doc` prints
for no argument, and `doc_search` takes the `limit` the flag takes. What `souther api` selects with
`--search` and `--source` is a tool each. `stdlib_api_search` answers every match, so it takes no
count.

The schema a client reads is the one the server enforces: every argument publishes its domain, and
one no tool declares is refused rather than dropped.

A document that sends its reader somewhere writes the operation rather than one caller's spelling
of it, so what a client is told to do next is a tool call and what a reader at a prompt is told to
do next is a command. A topic that documents an interface only one caller has is on that caller's
listing alone, and still read by name — `cli/run` is not on a client's map and answers when asked
for.

A long answer arrives in parts. Every tool hands back as much as one answer carries — at most
16,000 characters, the line saying how to carry on included — and ends with how much is left and
the `cursor` that reaches it; ask the same tool again with the same arguments and that `cursor`.
How much arrives at once is a question about this wire rather than about any one answer on it, so
the argument is on every tool and not only the ones expected to be long.

That line names the cursor and not the call, because the call is the caller's. Written back out, a
caller's own arguments would be inside an answer whose size this server is promising to bound, and
arguments can be longer than the bound.

A part stops where the document says to: a heading, failing that a blank line, failing that the end
of a line. A line or a code block longer than one answer carries has no such place in it, and is
cut where the count runs out — a bound a document could talk this server out of would not be one.

The cursor is this server's to read, so it goes out as it came in: where it points is checked
against the answer it is carried back to, and one measured against a different answer is refused
rather than resumed at.

<!-- souther-section: lsp -->
## lsp

```
souther lsp
```

Serves the language server over the Language Server Protocol on stdio: diagnostics, the document
outline, hover, go-to-definition, find-references, name completion, quick-fix code actions, rename,
formatting, code lenses and semantic tokens. Names are resolved over the workspace the client
announces, so a definition, a reference and a rename reach the module that imported the name and
the module that exposed it alike.

The workspace is read as sources and nothing else. A module a source imports is found as the `.sou`
it is under the workspace folders and compiled by this server; a class file in the workspace, such
as one a build left in `target/classes`, is never loaded, since a workspace can be a repository
somebody else wrote and a class loaded is code run.

The same server the shaded `souther-lsp.jar` runs, in this command line's own process. An editor
that already has this compiler on the path has the server too, and cannot end up running one built
from a different release than the compiler its build uses.

An agent harness that speaks both protocols takes this alongside `souther mcp`, and what each
answers is a different question. `mcp` says what Souther is — the specification, the stdlib surface,
a dependency's API — and answers it without a source file. `lsp` says what one source means, and
answers nothing without one.

Nothing but the protocol goes to stdout, since the protocol has all of it; a refusal to start goes
to stderr.

<!-- souther-section: help -->
## help

```
souther help [<command>]
```

What this command line takes. With no argument it lists every command with a line saying what it is
for; with a command it writes that command's arguments and every option the command takes, each with
what the option means there. `souther <command> --help` asks the same thing and is answered the same
way, and so is `-h`.

The answer goes to stdout under a zero exit code. Everything this writes used to be reachable only
from a failure — no command, an unknown one, a missing argument — so it went to stderr and the exit
code said the line was wrong. Reading it meant writing a line you knew would be refused, and piping
it anywhere gave you an empty pipe.

A section lists the options the compiler will resolve against that command, so an option two
commands take is written under both. `--behavior` is `run`'s, `examples`' and `query`'s, and what it
selects is not the same question in each: it chooses which behavior `run` drives, and narrows what
`examples` reports on and what `query` answers for. Each section says the one that holds there.

`--help` outranks what is wrong with the line. `souther compile --nonsense --help` writes compile's
section and exits zero rather than refusing the option, because a line asking what a command takes is
asking for the reason it is wrong. What does not ask is a line where the token stands in an option's
value: `souther run m.sou --input --help` hands `run` the input `--help`, and that is read as the
value it is, not as a request.

<!-- souther-section: version -->
## version

```
souther version
```

Which Souther this is, on stdout under a zero exit code. `souther --version` asks the same thing and
is answered the same way, and so does `--version` written after any command.

The version is read from the jar's manifest, which the build fills from the one place the project's
version is written. Run from class files rather than from a distribution there is no manifest, and
the answer is `unreleased` — a true statement about a build tree, and not a version anything
resolves.

The same reading is what `lsp` tells an editor and what `mcp` tells an agent harness as their
`serverInfo`, so which Souther this is has one answer whoever asks it.

<!-- souther-section: shared-options -->
## Options every command shares

| Option | Meaning |
| --- | --- |
| `--format human\|json` | how to render a compile error (default `human`) |
| `--lang <tag>` | message locale, e.g. `ja` or `en`. Overrides `SOUTHER_LANG`; with neither, `en`, which is what the shipped documents are written in |
| `--color auto\|always\|never` | color the human output (default `auto`) |
| `--help`, `-h` | what this command takes, and what its options mean |
| `--version` | which Souther this is |

`--help` and `-h` are taken by every command, including `help` itself. So is `--version`, which
answers and runs nothing else, and answers ahead of whatever is wrong with the line: which compiler
read it is not a question about it. `--format` and `--color` apply to `compile`, `run`,
`examples` and `query`; `--lang` to those and to `init`, which writes what it did in the language the line asks
for. Passing one of them to a command that does not take it is an error.

Because every command takes `-h`, no command reads that token as a file name. A single dash is
otherwise read as a path by any command that has no such option — a file may be named `-d` — and
this is the one short option that rule no longer reaches.

`--format` and `--color` take the values written above and no others. A value outside the set is
refused rather than read as the default: a caller that asked for `--format jsn` was answered with a
human snippet and the exit code the JSON run gives, which is the answer to a question they did not
ask.

`--lang` is not a closed set in the same way. What it takes is a language tag, and a language this
compiler ships no catalog for is answered from the English base — `fr` is a language somebody may
read, and that nobody has translated the messages into yet is not a mistake in what they wrote. What
is refused is a tag that is not one: `--lang en-!!` named nothing after `en`, and was read as `en`
with the rest dropped. `_` is accepted where `-` belongs, so a POSIX-style `ja_JP` names Japanese in
Japan; what that produces is held to being a language tag like any other, so `ja_JP.UTF-8` is
refused rather than read up to the codeset.

`SOUTHER_LANG` names a language the same way and is held to the same tags, and a refusal says which
of the two was written. Only the value the precedence chose is read: with `SOUTHER_LANG` set to
something that is not a tag, a line writing `--lang en` compiles, because the variable is not what
named the language.

What counts as naming one differs between the two. A shell unsets a variable by exporting it empty,
so a blank `SOUTHER_LANG` is a variable nobody set. A blank `--lang` is not a line that left the
option out — somebody wrote a value where a language goes — so it is refused, rather than answered
under whatever the environment says.

`--color` is read where the human renderer is built, and `--format json` builds the other one, so a
line that writes both is refused. It is refused whichever value `--color` was given, `auto` included:
the default in force where nobody wrote the option and the same value written out are not the same
statement, and a line that asked for a colour policy is told that nothing here reads one rather than
being answered as though it had asked for nothing. The refusal is what says it because the JSON
stream cannot: it is one diagnostic per line and a sentence among them is a line its reader parses as
nothing.

`--lang` chooses the language a compile error is written in, and nothing else. The documents `souther
doc` answers from are in English whichever language is chosen; a diagnostic's code is the same string
in every language, so it stays the name to look the answer up by.
