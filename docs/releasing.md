# Releasing

develop never carries a release version. It carries the snapshot of the version after the last one
released, and the number a release is cut at is set on `main`. That is what keeps a release to one
pull request: bumping develop to the release version and taking it back off afterwards were two
more, and both existed only because develop had been made to claim a number it was not.

## Cutting one

The notes are written by hand. Everything after them is done by `bin/release-step <step> <version>`,
one step per run, in this order:

| Step | Does | Below |
| --- | --- | --- |
| `check` | Refuses unless develop's tip has the notes, is at `<version>-SNAPSHOT`, holds all of main, and CI and the slow tests passed on it | before 2 |
| `pr` | Opens the release pull request, then stops until a person merges it at the commit it checked | 2, 3 |
| `set-version` | Sets the version on the merge, which must be main's tip and hold what was checked, and pushes it | 4 |
| `tag` | Tags the commit that set the version, if it changes nothing else, and pushes the tag | 5 |
| `build` | Waits for the release workflow, and runs a failed run's failed jobs again until the run has had three attempts. Starts the workflow if the tag's push has not, five minutes after the tag was made | 5 |
| `central` | Publishes the bundle the release records to Maven Central and waits until Central serves it | 6 |
| `develop` | Takes main into develop and moves develop to the snapshot of the next patch version; a minor release next sets its own by hand | 7 |

Run it in a clone kept for releasing, with develop's tip checked out: the steps are the checkout's
`bin/release-step`. A step that changes files does so in a worktree of its own at the commit origin
has, so the clone's checkout is not changed, and two steps do not run at once in one clone. A step
decides what to do from what GitHub,
origin and Maven Central say has already happened, and keeps nothing on the machine. So a step that
stopped is run again, and goes on from where it stopped. It ends with status 0 when it is done, 3
when it stopped for a person (the last line says what to do), and 1 when it refused or a command it
ran failed (the last line says which). The lock is the clone's, so run the steps from one clone
only: two clones running `central` at once could both upload.

What is released is what was checked. `pr` writes the commit it checked into the pull request and
says to merge with `gh pr merge <number> --merge --match-head-commit <commit>`, so nothing pushed to
develop since goes in, and refuses to leave it to be merged while main holds a commit it does not.
The steps after it refuse a merge whose tree is not that commit's, a main that moved past the merge
before the version was set, a version set anywhere but on the merge, and a commit setting it that
changes anything but pom lines from `<version>X.Y.Z-SNAPSHOT</version>` to `<version>X.Y.Z</version>`
and a new copy of the shipped schema kept for the version. Any of these
gives the version up, as a tag on the wrong commit does.

The slow tests are the ones the nightly job runs. The job checks its branch out by name, so it writes
the commit it tested as an annotation titled `Tested`. `check` reads that annotation, and when no job
has tested develop's tip it starts the nightly job on develop and waits for it. A scheduled run uses
main's `ci.yml`, so its jobs are found this way only once main has it.

`central` writes a comment on the release pull request saying it is uploading, and another once
Central has published. The first is written by `bin/publish-to-central.sh` itself, through
`SOUTHER_BEFORE_UPLOAD`, once everything that can fail without uploading is done: the bundle's
attestation, its contents, the signatures and the token. So a failure before it leaves no comment,
and the step is run again once what failed is put right. A run that finds the first comment and not
the second does not upload again, and says where to look: what an upload became is only on the
Portal, under the deployment `souther-<version>`.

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

6. Publish to Maven Central the bundle the release workflow built, once the workflow has passed:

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
   tag, so a clone without the tag is refused. It holds every file to the checksums the build wrote
   beside it, refuses a snapshot and more than one version, signs every file with your gpg key
   (`SOUTHER_GPG_KEY` names one other than the default), and uploads it to the Central Portal as
   the user token of the server `central` in `~/.m2/settings.xml`. With `--rehearse` it does
   everything but the upload.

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
