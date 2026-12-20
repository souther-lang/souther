# Releasing

develop never carries a release version. It carries the snapshot of the version after the last one
released, and the number a release is cut at is set on `main`. That is what keeps a release to one
pull request: bumping develop to the release version and taking it back off afterwards were two
more, and both existed only because develop had been made to claim a number it was not.

## Cutting one

The notes are written by hand. Everything after them is done by `bin/release-step <step> <version>`,
one step per run, in this order:

| Step | Does | Done when | Below |
| --- | --- | --- | --- |
| `check` | Refuses unless develop's tip has the notes, is at `<version>-SNAPSHOT` in the root pom and as the parent of every module it names (no module declaring another version of its own), holds all of main, and CI and the slow tests passed on it | the same | before 2 |
| `pr` | Opens the release pull request, then stops until a person merges it at the commit it checked | main holds the merge, the merge's tree is the checked commit's, and the commit after it on main, if any, sets the version on it | 2, 3 |
| `set-version` | Sets the version on the merge, which must be main's tip, and pushes it | the commit after the merge on main holds exactly what setting the version on the merge makes | 4 |
| `tag` | Tags that commit and pushes the tag | origin has `v<version>` annotated on it | 5 |
| `build` | Waits for the release workflow, and runs a failed run's failed jobs again until the run has had three attempts. Starts the workflow if the tag's push has not, five minutes after the tag was made | the release holds every asset, and a run keeps the bundle whose digest it records | 5 |
| `central` | Uploads that bundle to the Central Portal, records the deployment, and waits until Maven Central serves the version | Maven Central serves the compiler's pom | 6 |
| `develop` | Takes main into develop and moves develop to the snapshot of the next patch version, holding the commit to exactly what setting that snapshot on the merge makes; a minor release next sets its own by hand | develop holds the tag, and its root pom and every module's parent are at one snapshot of a later version | 7 |

What a step is done at is what the next one starts from, asked by the same function in both; the
exception is `central`, which asks for the bundle only when it uploads, since a run that goes on
from a deployment needs none. `build` and `central` are done once Maven Central serves the version,
whatever has become of the release's assets or the bundle since.

Run it in a clone kept for releasing, with develop's tip checked out: the steps are the checkout's
`bin/release-step`. A step that changes files does so in a worktree of its own at the commit origin
has, so the clone's checkout is not changed, and two steps do not run at once in one clone. A step
decides what to do from what GitHub,
origin and Maven Central say has already happened, and keeps nothing on the machine. So a step that
stopped is run again, and goes on from where it stopped. It ends with status 0 when it is done, 3
when it stopped for a person (the last line says what to do), and 1 when it refused or a command it
ran failed (the last line says which). The lock is the clone's, so run the steps from one clone
only: two clones running `central` at once could both upload.

The machine needs `git`, `gh` signed in, `jq`, `curl`, `openssl`, `unzip`, `awk`, `python3` and
`perl` on the PATH, and `gpg` and `java` for `central`; a step refuses to start without the first
eight. macOS with the Command Line Tools has all but `gh`, `jq`, `gpg` and `java`, and so do the
GitHub runners that test the steps. Nothing a step runs asks anything on the terminal, so git's and
gh's credentials must be at hand without a prompt: a command that would ask fails instead.

What a step has done that only it can say it records as a comment on the release pull request
beginning `release-step: `, and the steps read only such comments written as the GitHub user they
run as: anyone can comment on a pull request, and anyone with write access can edit its body. A
comment beginning so by another user stops a step for a person, as it may be another person running
the steps. Every such comment is made the same way: a step goes on, and ends, only once GitHub
lists the comment it made, so the run after it reads it, and refuses when GitHub has not listed it
by its limit. What a step does after a record, it does only once the record is listed.

What is released is what was checked. `pr` records each commit it checked in such a comment, and
the body of the pull request names none, so nothing there says a commit was checked that no record
says was. It says to merge with `gh pr merge <number> --merge --match-head-commit <commit>`, so nothing pushed to
develop since goes in, and refuses to leave it to be merged while main holds a commit it does not.
The steps after it refuse a merge whose tree is not that commit's, and a commit after the merge on
main that is anything but the version set on it. They ask this of the commit after the merge and not
of main's tip, so a step run again for a version released before reads it alike once main has moved
on. What setting the version
makes is worked out from the merge and compared whole: every reactor pom, the root's and that of
each module its `<modules>` names, with each line that is `<version>X.Y.Z-SNAPSHOT</version>` made
`<version>X.Y.Z</version>`; the schema the compiler ships, copied under the version's name unless
the merge keeps one for it; and every other file as the merge has it. A commit that sets the version
in part is refused as one that does more is. `tag` asks this before tagging, and `set-version` of
its own commit before pushing it. `develop` holds its commit to the same, worked out from main
taken into develop: every line `<version>X.Y.Z</version>` made the next snapshot, and nothing else.

The reactor has one reader, `bin/reactor.py`, which every step asks and which
`bin/publish-to-central.sh` asks of the tag it publishes, handing the modules it read to
`bin/RequireCentralBundle.java`. So what is checked, set, tagged and published is one reactor, and
a pom written in a way one of them would read otherwise than another cannot arise. It reads the poms
as XML, by the elements Maven reads: the root's version, the modules its `<modules>` names, each
module's parent version and any version of its own. What setting a version is expected to make is
read back the same way, so a pom that declares the version otherwise than on a line of its own is
refused before anything is pushed rather than set in part. What it cannot read as Maven would is
refused: modules named in a profile, a module with modules of its own, a root with a parent or no
version, and a module named by anything but a relative path within the repository. A refusal once something is on main that should not be gives the
version up, as a tag on the wrong commit does, and says so. `set-version`'s own refusal before its
push is not one: it says which of `bin/set-version.sh` and the step's expectation to look at.

The slow tests are the ones the nightly job runs. The job checks its branch out by name, so it writes
the commit it tested as an annotation titled `Tested`. `check` reads that annotation, and when no job
has tested develop's tip it starts the nightly job on develop and waits for it. A scheduled run uses
main's `ci.yml`, so its jobs are found this way only once main has it.

`build` finds the bundle by the digest the release records, whatever the run that kept it
concluded: the bundle is kept before the assets are attached, so a run can fail after attaching
them, and its bundle is the release's all the same. Every list a step decides something is missing
from, the runs of the tag, each run's artifacts and the release's assets among them, is read page
by page to its end, so what was not read is never taken for what is not there.

`central` writes three comments on the release pull request: that it is uploading, the id of the
deployment the Portal took the upload as, and that the Portal has published it. The first two are
made while `bin/publish-to-central.sh --submit` runs, through `SOUTHER_BEFORE_UPLOAD` once
everything that can fail without uploading is done (the bundle's attestation, its contents, the
signatures and the token), and through `SOUTHER_AFTER_UPLOAD` once the Portal has answered with
the id. Both run `bin/release-step --record`, which makes the comment as every record is made and
returns once GitHub lists it, so the upload begins only once a later run would read that it did. A
failure before the upload is refused with what to do: delete the comment saying it was uploading,
if GitHub came to list one, and run the step again once what failed is put right. The run keeps the
id besides, and writes the second comment itself when `SOUTHER_AFTER_UPLOAD` could not. A run that
finds the id asks the Portal how that deployment is (`bin/publish-to-central.sh --state <id>`) and
never uploads again; it waits two hours at most, as `build` does, and stops for a person when the
Portal has not finished. A deployment the Portal failed is refused, with where to read why. A run
that ended after the first comment was listed and before the second was leaves an upload nothing
names, and the run after it stops for a person: what it became is then only on the Portal, under
the deployment `souther-<version>`. An upload is said to be refused only when the Portal answers
with a status that refuses the request as it was made (400, 401, 403, 413, 429). An upload with no
answer, or with any other error, a 502 or 504 a proxy gives for a request the Portal may have taken
among them, is one whose outcome is not known, and the script says so rather than either.

A step that waits stops for a person at its limit: an hour each for CI and for the slow tests in
`check` and `pr`, two hours for `build` and `central`. A comment a step made that GitHub has not
listed in two minutes is refused. `RELEASE_STEP_WAIT` caps each of them. Every request to another
service has a limit of its own, so none holds a step past every limit: five minutes for GitHub and
for git's fetch and push (`RELEASE_STEP_REQUEST_LIMIT` sets it), a minute for asking Maven Central
or the Portal, half an hour for the upload. curl keeps its own limit; `gh` and git are run by
`bin/limited.pl`, which waits outside them and ends what is still running at the limit, its
children with it, whether or not it takes signals (`gh` ignores the alarm a limit inside it would
send). A wait can go past its limit by one request's. A command that fails while it waits, a
network error or a request past its limit among them, ends the run with status 1, and the step is
run again.

The numbered steps below are what the steps do, and what to do by hand when one stops.

1. Write the release notes in `docs/releases/<version>.md` and land them on develop through a pull
   request of their own, so they are reviewed like anything else a reader is handed. They are the
   text of the GitHub Release: the release workflow refuses a tag whose commit has no notes for its
   version before it builds anything. They are for someone using Souther, not someone reading its
   history — what they can do now that they could not, and what they have to change. A minor
   release opens with what it is for, one section per headline with an example of it, before
   anything is listed. What breaks an existing model, jar or report consumer goes under
   Compatibility. Each ADR is named where its change is.

2. Open the release pull request, `develop` into `main`, titled `Souther <version>`. The notes
   already say what changed, so the body points at them and says what was checked.

3. Merge it. develop survives the merge because a repository ruleset refuses to delete it: this
   repository deletes a head branch on merge, and the head of a release pull request is develop.
   It was deleted that way once, at `0.1.0-rc5`, and restored by pushing the commit back under the
   name.

4. On `main`, set the version and commit it there:

   ```sh
   git switch main && git pull
   bin/set-version.sh <version>
   git commit -am "Bump the reactor to <version>"
   git push
   ```

   A version is three numbers, then `-rcN` for a release candidate (`0.6.0-rc1`, as every
   candidate so far has been tagged), `-SNAPSHOT`, or nothing: `bin/version.ere`, which the script
   refuses anything else by. The Linux packages and the Windows archives are named and ordered by
   spellings defined on those versions alone, and a spelling cannot be changed once something has
   been published under it, so `0.6.0-rc.1` or `0.6.0-1` is refused rather than published out of
   order.

   Setting a version that is not a snapshot records the adequacy report's schema as this release
   ships it: the script stages it under
   `souther-compiler/src/test/resources/souther/compiler/schema/released/<version>/`, and the commit
   above carries it. The `schemaVersion` it writes is frozen from then on, if it was not already. A
   copy is never rewritten, and every release adds its own, so the tests hold each frozen version to
   accepting what every release of it accepted, and refuse a release that has no copy or ships a
   schema other than its copy.

5. Tag that commit and push the tag:

   ```sh
   git tag -a v<version> -m "Souther <version>"
   git push origin v<version>
   ```

   The release workflow runs on the tag: it builds once, makes the Windows distributions and the
   Debian and Arch Linux packages from that build, installs and runs each of them, and only then
   attaches `souther`, `souther.jar`, `souther-lsp.jar`, `souther.tmLanguage.json`, the Windows
   distributions, the `.deb` and `.pkg.tar.zst` packages and `SHA256SUMS` to the GitHub Release.
   It gives the Release `docs/releases/<version>.md` as its text, with each
   paragraph on one line (`bin/release-notes.sh`), since a Release renders a line break inside a
   paragraph as a break. A version
   with a hyphen in it is published as a prerelease, which the workflow reads off the tag rather
   than being told.

6. Publish to Maven Central the bundle the release workflow built, from the run that kept the
   bundle whose digest the release records, once the release holds every asset:

   ```sh
   gh run download <run> -n central-bundle -D <directory>
   bin/publish-to-central.sh <directory>/central-bundle.zip
   ```

   On a tag the workflow builds with `mvn deploy -Prelease`: the build whose tests pass is the one
   the publishing plugin stages and bundles, and the profile stops it there, with no credentials in
   the workflow. The profile neither signs nor uploads, wherever it runs, so the bundle is the one
   way a release reaches Central. Nothing is built again to publish it, because a second build is a
   second set of jars and nothing would say they are the ones that were tested. The run keeps the
   bundle for 90 days; one not published by then cannot be, and the next version is released.

   The workflow runs `bin/publish-to-central.sh` on the bundle up to the upload before keeping it,
   and so holds it to `bin/RequireCentralBundle.java`: every file the poms publish, a pom for a
   module packaged as one and a pom, jar, sources jar and Javadoc jar for one packaged as a jar, at
   the one version, and nothing signed. A pull request that changes the release build runs the same,
   on a tag made on the runner and pushed nowhere, so the profile's checks and its bundle are not
   first met on a tag; what it cannot rehearse is the publishing job, which needs a tag. That job
   attaches the assets to a release only if the release holds none yet, attaches the bundle's
   digest with them as `central-bundle.zip.sha256`, and attests both.

   `bin/publish-to-central.sh` refuses a bundle `gh attestation verify` does not find attested as
   built by `release.yml` on the tag of its version, and one whose digest is not the one the
   release records. It holds the bundle to `bin/RequireCentralBundle.java` with the poms of the
   tag, read by `bin/reactor.py` as the steps read them, so a clone without the tag is refused. It holds every file to the checksums the build wrote
   beside it, refuses a snapshot and more than one version, signs every file with your gpg key
   (`SOUTHER_GPG_KEY` names one other than the default), and uploads it to the Central Portal as
   the user token of the server `central` in `~/.m2/settings.xml`. By itself it waits until the
   Portal says the deployment is published or failed. With `--rehearse` it does everything but the
   upload; with `--submit` it does not wait, and `--state <id>` asks how a deployment is, which
   is how `central` uses it.

   What is checked and what is a rule kept by hand are these. Checked: the bundle was built by this
   repository's release workflow on the tag of its version, is unchanged since, holds what the
   tag's poms publish, and is the bundle of the run whose assets the release carries; a second run
   of the tag attaches nothing, even one running at the same time, since a tag's publishing jobs
   run one at a time and none overwrites an asset. Kept by hand: nobody deletes or replaces a
   release's assets, its record of the bundle among them, since the repository does not make a
   release immutable.

   A publishing job that fails part way leaves a release holding some of its assets, and no run
   of the tag finishes it: the version is given up, as for a tag pushed for the wrong commit, and
   the next is released. One that failed before attaching anything leaves a release holding
   nothing, and running its failed jobs again attaches to it.

   The build reads the commit from git and writes it into every jar's manifest as
   `Implementation-Revision`, so a consumer that resolved `souther-compiler` can read the commit
   from the jar without going through the tag. What makes that true is checked rather than
   assumed. `-Prelease` fails on a change HEAD does not record, on a file git ignores in a place the
   build reads (`bin/require-clean-checkout.sh`: each module's `src`, and what the root pom lists as
   `souther.build.reads`), unless the commit is a full object id, unless `v<version>` points at
   it, and unless it is HEAD of the tree being built (`bin/require-revision-is-head.sh`: the
   plugin that reads it takes a linked worktree for the main checkout, so a build by hand runs in
   the main checkout or a clone); and it cleans every module before building it, so nothing an
   earlier build wrote goes in.
   An ignored file the build never reads, an editor's settings or `.DS_Store`, is no reason to
   refuse.

   A `v*` tag is protected by a repository ruleset that forbids updating and deleting it, with no
   bypass. A tag pushed for the wrong commit is not moved: the next version is released instead.

   The upload is published once the Portal has validated it, with nothing left to do there. Every
   module goes up except the ones whose pom sets
   `souther.publish.skip`, each saying there why it is not a Maven artifact; souther-parent goes up
   with them, being the pom they name as their parent. The really-executable jar and the language
   server are distributed through GitHub Releases instead.

7. Take main into develop and move develop to the next snapshot, in one commit straight to develop:

   ```sh
   git switch develop && git pull
   git merge --no-commit --no-ff main
   bin/set-version.sh <next version>-SNAPSHOT
   git commit -am "Take develop to the snapshot after the release"
   git push
   ```

   The merge is what keeps the next release to one pull request. Both branches write the version
   line, so unless develop holds the commit that set the released number, each side has changed that
   line since their common ancestor and every module's pom comes back as a conflict. With the merge
   here, the next release's merge base is the bump on main, main has not touched the line since, and
   only develop has.

   `set-version.sh` runs before the commit so that no commit on develop ever carries a release
   version: what the merge brings in is written over while it is still staged. What develop ends up
   with is the version just released being behind it rather than ahead.

   No pull request. The whole of it is a merge and what `set-version.sh` wrote, there is nothing in
   it to review, and it is the tail of a release rather than work anyone is proposing. This is the
   one change to develop that goes straight there; anything carrying a decision still opens one.

## Giving a version up

A version is given up when a step says to give it up: what it refused is on main, on a tag or in a
release, and cannot be taken back. Every other refusal says what to put right before running the
step again. Nothing already pushed is taken back: a `v*` tag cannot
be moved or deleted, and main keeps the commit that set the version. What a person does instead is
leave the given-up version where nobody takes it for a release, and put develop where `check`
starts the next one.

1. If the version has a GitHub Release, mark it a prerelease, so it is not the latest, and add a
   first line to its text saying the version was given up and which version replaces it.

2. If Maven Central serves the version, it was not given up: it is released, and the steps go on
   from `develop`. A deployment the Portal holds and has not published is dropped on
   https://central.sonatype.com/publishing/deployments.

3. Take main into develop and set the snapshot of the version that replaces it, as in 7 above:

   ```sh
   git switch develop && git pull
   git merge --no-commit --no-ff main
   bin/set-version.sh <next version>-SNAPSHOT
   git commit -am "Take develop past the given-up <version>"
   git push
   ```

4. Write the notes of the next version, `docs/releases/<next version>.md`, through a pull request
   as in 1. What the given-up version's notes said goes in them, since nobody got it.

What the next release starts from is then the same as after any release: develop holds main, every
pom on it is at `<next version>-SNAPSHOT`, and it has the notes for that version. `bin/release-step
check <next version>` asks exactly this, and refuses until it holds.

## The snapshot

`<version>-SNAPSHOT` on the Central Portal's snapshot repository is a commit of develop, published
by hand. CI publishes nothing, a snapshot or a release. Publish once CI has passed
on develop's tip, from a checkout of it with nothing uncommitted:

```sh
git switch develop && git pull
mvn -Psnapshot deploy
```

The `snapshot` profile holds the coordinate to that meaning, as the `release` profile holds a
release to its tag. The repository keeps one coordinate per version and every publication
overwrites it, so a publication from anywhere else would silently replace what develop published.
The profile refuses a version that is not a snapshot, what the `release` profile refuses of the
tree (a change HEAD does not record, or an ignored file where the build reads), and a HEAD that is
not the commit develop points at on origin (`bin/require-develop-tip.sh`); and it cleans every
module before building it. A plain `mvn deploy` publishes nothing: the publishing plugin is used
only by the two profiles.

A release is what its tag builds, and a snapshot dependency builds to whatever was published under
it last, so the `release` profile refuses one. The `snapshot` profile allows one, because what it
publishes is replaced by the next publication and promises nothing a dependency's moving could
break.

A release and a snapshot go through the same plugin and not to the same place. A release is
uploaded to the Portal as one deployment, validated there and then published to Maven Central; a
snapshot is deployed straight to the snapshot repository, which Maven Central does not serve. A
build resolves a snapshot only if it declares
`https://central.sonatype.com/repository/maven-snapshots/` as a snapshot repository. The modules
left out are the same for both, being the ones that set `souther.publish.skip`.

## The examples

`souther-lang/examples` pins the compiler in four places and has a `bin/set-version.sh` of its own.
What it builds against is the version its own build names, and a snapshot only resolves there if
its build declares the snapshot repository above. Building it against a release is a check on the
release, and worth doing before cutting one — but it is not a step of the release, and a red
examples build is a thing to fix there rather than a reason to hold the tag.
