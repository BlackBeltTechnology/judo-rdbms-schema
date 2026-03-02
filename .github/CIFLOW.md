# CI/CD Flow — Development Versions and Branch Handling

This document describes the branching strategy, version numbering, and GitHub Actions CI/CD pipelines used by the judo-rdbms-schema project. The workflow is based on GitFlow.

## Branches

The branching model follows [GitFlow](https://www.atlassian.com/git/tutorials/comparing-workflows/gitflow-workflow):

| Branch Pattern | Base | Purpose |
|---|---|---|
| `develop` | — | Main development branch; latest active-version sources |
| `feature/JNG-<number>_short_summary` | `develop` | New features targeting the current active version |
| `(release/)X.Y.Z` | `develop` | Stabilisation branch for a release (`release/` prefix reserved for CI) |
| `bugfix/JNG-<number>_short_summary` | release branch | Bug fixes applied to release, then merged forward |
| `support/JNG-<number>_short_summary` | release branch | Minor enhancements to a previous release |
| `master` | — | Latest released sources |
| `hotfix/JNG-<number>_short_summary` | `master` | Emergency patches applied to both `master` and `develop` |

### Branch Lifecycle

```mermaid
gitGraph
   commit id: "initial"
   branch develop
   commit id: "dev-1"
   branch feature/JNG-1
   commit id: "feat-1"
   commit id: "feat-2"
   checkout develop
   merge feature/JNG-1 id: "merge-feat-1"
   branch release/1.0-beta1
   commit id: "rc-1"
   branch bugfix/JNG-4
   commit id: "fix-1"
   checkout release/1.0-beta1
   merge bugfix/JNG-4 id: "merge-fix"
   checkout develop
   merge release/1.0-beta1 id: "merge-release"
   checkout master
   merge release/1.0-beta1 id: "release-1.0"
```

## Version Numbers

Version numbers follow semantic versioning with these rules:

| Event | Version Change |
|---|---|
| Start a `feature/` branch | No change |
| Start a `release/` branch | Bump 2nd number on `develop` |
| Start a `bugfix/` branch | No change (applied to release before merge to `master`) |
| Start a `support/` branch | Bump 3rd number |
| Start a `hotfix/` branch | Bump 4th number |

On non-release branches (e.g. `develop`, `increment/*`), the deployed version has the format:

```
major.minor.qualifier.YYYYMMDD_HHmmss_commitHash_branchName
```

On `master` and `release/*` branches, the version is taken directly from `pom.xml` (without `-SNAPSHOT`).

## GitHub Actions Workflows

The CI/CD system is composed of four interconnected workflows.

### Workflow Interaction Overview

```mermaid
flowchart TD
    push_develop["Push / PR on develop"]
    push_release["Push / PR on master, release/*"]
    manual_release["Manual trigger: release.yml"]
    merge_tag["Push tag: merge-pr/*"]
    push_master["Push on master"]

    build["build.yml"]
    merge_pr["merge-pr-tagged.yml"]
    create_release["create-release-on-master.yml"]
    release["release.yml"]

    push_develop --> build
    push_release --> build
    build -->|"creates merge-pr/<version> tag\n(on increment/*, release/*)"| merge_tag
    merge_tag --> merge_pr
    merge_pr -->|"merges to master\n(if version = major.minor.qualifier)"| push_master
    merge_pr -->|"squashes to develop\n(otherwise)"| push_develop
    push_master --> create_release
    manual_release --> release
    release -->|"creates PRs on master + develop"| build
```

### build.yml

Triggered on push to `develop` or pull requests targeting `develop`, `master`, `increment/*`, or `release/*`.

```mermaid
flowchart TD
    A["Trigger: push/PR"] --> B{"Base branch?"}
    B -->|"master, release/*"| C["Version from pom.xml\n(without -SNAPSHOT)"]
    B -->|"develop, increment/*"| D["Version:\nmajor.minor.qualifier.date_commitId_branch"]
    C --> E["Build & deploy to Nexus"]
    D --> E
    E --> F["Create git tag v<version>"]
    F --> G{"Base branch?"}
    G -->|"increment/*, release/*"| H["Create tag merge-pr/<version>"]
    H --> I["Triggers merge-pr-tagged.yml"]
    G -->|"develop"| J["Build changelog"]
    J --> K["Create GitHub pre-release"]
```

### merge-pr-tagged.yml

Triggered when a `merge-pr/*` tag is pushed.

```mermaid
flowchart TD
    A["Trigger: merge-pr/<version> tag"] --> B{"Version format?"}
    B -->|"major.minor.qualifier"| C["Merge PR to master"]
    C --> D["Triggers create-release-on-master.yml"]
    B -->|"other format"| E["Squash PR to develop"]
    E --> F["Triggers build.yml"]
    C --> G["Delete merge-pr/<version> tag"]
    E --> G
```

### create-release-on-master.yml

Triggered on push to `master`.

```mermaid
flowchart LR
    A["Trigger: push on master"] --> B["Get version from tag"]
    B --> C["Build changelog"]
    C --> D["Create GitHub release\n(latest)"]
```

### release.yml

Triggered manually with a version parameter (`auto` or `major.minor.qualifier`).

```mermaid
flowchart TD
    A["Manual trigger\nwith version"] --> B{"Version = 'auto'?"}
    B -->|Yes| C["Version from pom.xml\n(without -SNAPSHOT)"]
    B -->|No| D["Use given version"]
    C --> E["Compute next version\n(qualifier + 1)"]
    D --> E
    E --> F["Create PR on master\nwith release version"]
    E --> G["Create PR on develop\nwith next version"]
    F --> H["Triggers build.yml"]
    G --> H
```

## Development Rules

> **Important:** There is no commit without a ticket number. Every pull request and commit must include a `JNG-xxx` reference from [JIRA](https://blackbelt.atlassian.net/jira/dashboards).
