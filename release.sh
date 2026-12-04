#!/usr/bin/env bash
#
# Release: 1.0.0-SNAPSHOT -> 1.0.0 -> build (and Maven Central) -> tag 1.0.0 -> 1.0.1-SNAPSHOT.
#
#   ./release.sh                 asks before releasing, publishes nothing, leaves pushing to you
#   ./release.sh -y              no question
#   ./release.sh --push          also pushes the branch and the tag (origin)
#   ./release.sh --publish       also publishes to Maven Central (release versions only);
#                                this CANNOT be undone
#   ./release.sh --keep-version  does not touch the version: no "Release X" commit, no tag and no
#                                next SNAPSHOT; only builds the current version. --push is ignored,
#                                --publish works for release versions only
#   ./release.sh --local         installs the current version into the local Maven repository:
#                                --keep-version -y; --push and --publish are ignored
#   ./release.sh --publish-only  checks out the newest tag (by version, detached HEAD), builds and
#                                publishes it to Maven Central, then returns to the branch you were
#                                on; no version change, commit or tag, --push is ignored; implies
#                                --keep-version --publish, so it CANNOT be undone either
#   ./release.sh --dry-run       prints the steps and changes nothing (no commit, tag, version
#                                change or build; read-only Maven calls still run)
#   ./release.sh -h              prints this text (needs the koziolek-configuration environment too)
#
# Steps (each Maven call is a separate JVM, because versions:set rewrites pom.xml on disk and a
# running build would keep the old in-memory version):
#   1. versions:set -DremoveSnapshot             + commit "Release X"
#   2. mvn clean verify                          tests, quality checks, jar
#      with --publish: mvn clean deploy -Pdeployment
#                                                also sources, javadoc, GPG signatures and the upload;
#                                                waits until Central reports PUBLISHED, so a failed
#                                                validation fails the build and nothing is tagged
#   3. git tag -a X
#   4. versions:set -DnextSnapshot (PATCH + 1)   + commit "Prepare next development iteration"
#   5. git push (--push)
#
# Conventions:
#   git tag        X    (1.0.0, no "v": the same version in Maven and in the git tag)
#
# Needs:
#   - a clean working tree with at least one commit (not required with --keep-version, but
#     required with --publish-only, which switches the checkout);
#   - the koziolek-configuration environment (log_info, log_warn, log_error, yes_or_no; they are
#     exported to subshells, so nothing has to be sourced);
#   - for --publish: the server `central` and the property gpg.keyname in ~/.m2/settings.xml, and
#     the GPG key itself.
# Maven runs with -P'!sonar-local', so a release never sends an analysis to the Sonar server.
#
# If the build fails (step 2), the "Release X" commit is still there: fix the cause, then undo the
# commit with `git reset --hard HEAD~1` before releasing again.
set -euo pipefail
cd "$(dirname "$0")"

for fn in log_info log_warn log_error yes_or_no; do
    declare -F "$fn" >/dev/null || {
        echo "release: missing function $fn; the koziolek-configuration environment is required" >&2
        exit 1
    }
done

ASSUME_YES=false
PUSH=false
PUBLISH=false
KEEP_VERSION=false
DRY_RUN=false
LOCAL=false
PUBLISH_ONLY=false
for arg in "$@"; do
    case "$arg" in
        -y|--yes) ASSUME_YES=true ;;
        --push) PUSH=true ;;
        --publish) PUBLISH=true ;;
        --keep-version) KEEP_VERSION=true ;;
        --dry-run) DRY_RUN=true ;;
        --local) LOCAL=true ;;
        --publish-only) PUBLISH_ONLY=true ;;
        -h|--help) sed -n '2,/^set -euo/p' "$0" | sed '$d' | sed 's/^# \{0,1\}//'; exit 0 ;;
        *) log_error "Unknown option: $arg"; exit 2 ;;
    esac
done
# --local = --keep-version -y + mvn install; it never publishes anything.
if [ "$LOCAL" = true ]; then
    KEEP_VERSION=true
    ASSUME_YES=true
    if [ "$PUSH" = true ] || [ "$PUBLISH" = true ]; then
        log_warn "--push and --publish ignored: --local only installs locally."
    fi
    PUSH=false
    PUBLISH=false
fi

# --publish-only = --keep-version --publish on the newest tag; it never pushes.
if [ "$PUBLISH_ONLY" = true ]; then
    if [ "$LOCAL" = true ]; then
        echo "release: --publish-only cannot be combined with --local" >&2
        exit 2
    fi
    KEEP_VERSION=true
    PUBLISH=true
    PUSH=false
fi

die() { log_error "release: $*"; exit 1; }

# A check that stops a real run; in --dry-run it only reports what would stop it.
problem() {
    if [ "$DRY_RUN" = true ]; then
        log_warn "[dry-run] a real run would stop here: $*"
    else
        die "$*"
    fi
}

# Runs a command, or only prints it in --dry-run.
run() {
    if [ "$DRY_RUN" = true ]; then
        log_info "[dry-run] $*"
    else
        "$@"
    fi
}

# Maven for steps that build or change the project. PROFILES gets "deployment" added for --publish.
PROFILES='!sonar-local'
mvn_run() { run mvn -B -P"$PROFILES" "$@"; }

# Read-only, so it also runs in --dry-run.
pom_value() { mvn -q -N -P'!sonar-local' help:evaluate -Dexpression="$1" -DforceStdout; }

is_snapshot() { [[ "$1" == *-SNAPSHOT ]]; }

git rev-parse --verify HEAD >/dev/null 2>&1 || die "no commits yet, commit the current state first"

if [ "$PUBLISH_ONLY" = true ]; then
    LATEST_TAG=$(git tag --list --sort=-v:refname | head -n 1)
    [ -n "$LATEST_TAG" ] || die "--publish-only: there is no tag to publish"
    if [ -n "$(git status --porcelain)" ]; then
        problem "--publish-only: working tree is not clean, it would be lost by the checkout"
    fi
    ORIGINAL_REF=$(git symbolic-ref -q --short HEAD || git rev-parse HEAD)
    log_info "Publish only: tag $LATEST_TAG (now on $ORIGINAL_REF)."
    if [ "$DRY_RUN" != true ]; then
        git checkout -q "$LATEST_TAG"
        # Back to the original branch on every exit: success, failure or "no" at the question.
        trap 'git checkout -q "$ORIGINAL_REF" && log_info "Back on $ORIGINAL_REF."' EXIT
    else
        log_info "[dry-run] git checkout $LATEST_TAG"
    fi
fi

if [ "$PUBLISH_ONLY" = true ] && [ "$DRY_RUN" = true ]; then
    CURRENT=$LATEST_TAG
else
    CURRENT=$(pom_value project.version)
fi

if [ "$PUBLISH_ONLY" = true ]; then
    [ "$CURRENT" = "$LATEST_TAG" ] \
        || die "--publish-only: pom.xml of tag $LATEST_TAG has version $CURRENT, expected $LATEST_TAG"
    ! is_snapshot "$CURRENT" || die "--publish-only: tag $LATEST_TAG is a SNAPSHOT version"
fi

if [ "$KEEP_VERSION" = true ]; then
    VERSION=$CURRENT
else
    is_snapshot "$CURRENT" \
        || die "version $CURRENT is not a -SNAPSHOT; nothing to release (use --keep-version to build it as is)"
    VERSION=${CURRENT%-SNAPSHOT}
    TAG="$VERSION"
fi

# SNAPSHOT versions are never published (only --keep-version can get here with a SNAPSHOT version).
if [ "$PUBLISH" = true ] && is_snapshot "$VERSION"; then
    log_warn "--publish ignored: SNAPSHOT version $VERSION is never published."
    PUBLISH=false
fi

if [ "$KEEP_VERSION" != true ]; then
    if [ -n "$(git status --porcelain)" ]; then
        problem "working tree is not clean"
    fi
    if git rev-parse -q --verify "refs/tags/$TAG" >/dev/null; then
        problem "tag $TAG already exists"
    fi

    log_info "Release $VERSION (tag $TAG), then next development version (PATCH + 1)."
fi

# Asked also with --keep-version when publishing, because publishing cannot be undone.
if { [ "$KEEP_VERSION" != true ] || [ "$PUBLISH" = true ]; } \
    && [ "$ASSUME_YES" != true ] && [ "$DRY_RUN" != true ]; then
    if [ "$PUBLISH" = true ]; then
        log_warn "Version $VERSION will be published to Maven Central. This cannot be undone."
    fi
    log_info "Release $VERSION?"
    answer=$(yes_or_no n)
    case "${answer,,}" in
        y|yes) ;;
        *) log_warn "cancelled"; exit 1 ;;
    esac
fi

if [ "$KEEP_VERSION" != true ]; then
    mvn_run -q versions:set -DremoveSnapshot=true -DgenerateBackupPoms=false
    run git commit -m "Release $VERSION" -- pom.xml
else
    log_info "Build $VERSION as it is (--keep-version): no version change, no commit, no tag."
fi

if [ "$PUBLISH" = true ]; then
    BUILD=(clean deploy)
elif [ "$LOCAL" = true ]; then
    BUILD=(clean install)
else
    BUILD=(clean verify)
fi

[ "$PUBLISH" = true ] && PROFILES='!sonar-local,deployment'
if ! mvn_run "${BUILD[@]}"; then
    if [ "$KEEP_VERSION" != true ]; then
        die "build failed; the commit 'Release $VERSION' is still there. Fix the cause and run 'git reset --hard HEAD~1' to undo it before releasing again."
    fi
    die "build failed"
fi
# The remaining Maven calls only change the version.
PROFILES='!sonar-local'

if [ "$KEEP_VERSION" != true ]; then
    run git tag -a "$TAG" -m "Release $VERSION"

    mvn_run -q versions:set -DnextSnapshot=true -DnextSnapshotIndexToIncrement=3 -DgenerateBackupPoms=false
    if [ "$DRY_RUN" = true ]; then
        NEXT="<next SNAPSHOT>"
    else
        NEXT=$(pom_value project.version)
    fi
    run git commit -m "Prepare next development iteration $NEXT" -- pom.xml

    if [ "$PUSH" = true ]; then
        run git push origin HEAD "$TAG"
    fi
fi

if [ "$DRY_RUN" = true ]; then
    log_info "Dry run finished; nothing was changed."
elif [ "$KEEP_VERSION" = true ]; then
    log_info "Done. Version $VERSION built; nothing was committed or tagged."
elif [ "$PUSH" = true ]; then
    log_info "Done. Version $VERSION released."
else
    log_info "Done. Publish the tag and the commits with: git push origin HEAD $TAG"
fi
