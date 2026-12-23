<div align="center">

<img src="assets/icon.png" width="128" alt="GitTouch icon" />

# GitTouch

Unofficial full-featured GitHub client for Android.
Browse, edit, commit, review and download source code from your phone.

[![Platform](https://img.shields.io/badge/platform-Android%206.0%2B-3DDC84?style=for-the-badge&logo=android&logoColor=white)](#install)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.1-7F52FF?style=for-the-badge&logo=kotlin&logoColor=white)](https://kotlinlang.org)
[![Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?style=for-the-badge&logo=jetpackcompose&logoColor=white)](https://developer.android.com/jetpack/compose)
[![License](https://img.shields.io/badge/license-MIT-8B5CF6?style=for-the-badge)](LICENSE)

[![Stars](https://img.shields.io/github/stars/CanavarIT/GitTouch?style=flat-square&color=A371F7)](https://github.com/CanavarIT/GitTouch/stargazers)
[![Release](https://img.shields.io/github/v/release/CanavarIT/GitTouch?include_prereleases&style=flat-square&color=58A6FF)](https://github.com/CanavarIT/GitTouch/releases)
[![Downloads](https://img.shields.io/github/downloads/CanavarIT/GitTouch/total?style=flat-square&color=3FB950)](https://github.com/CanavarIT/GitTouch/releases)
[![Issues](https://img.shields.io/github/issues/CanavarIT/GitTouch?style=flat-square)](https://github.com/CanavarIT/GitTouch/issues)
[![Last commit](https://img.shields.io/github/last-commit/CanavarIT/GitTouch?style=flat-square)](https://github.com/CanavarIT/GitTouch/commits)

[Download](https://github.com/CanavarIT/GitTouch/releases) | [Features](#features) | [Build](#build-from-source) | [Roadmap](#roadmap)

</div>

---

## Overview

The official GitHub app for Android is limited by design: no source archive download, minimal code editing, and many website features are missing.

GitTouch aims to cover what github.com does, in a compact Material 3 interface with Material You accents, a GitHub-dark theme and animated transitions.

## Features

### Code and files
- Repository browser: branches, folders, breadcrumbs
- README rendering: Markdown, tables, task lists, images
- Code viewer with syntax highlighting and line numbers, image preview, copy and share
- Built-in code editor: edit, create, upload and delete files
- Syntax highlighting while editing; toggle word wrap in the editor
- Commit to the current branch or to a new branch
- Symbol bar above the keyboard: `Tab` `{}` `()` `[]` `;` `=` `<` `>`

### Downloads
- Source code as ZIP or tar.gz for any branch, tag or commit
- Release assets and single files
- Background download with a progress notification, saved to `Downloads/GitTouch`

### Collaboration
- Issues: browse, filter, create, comment, close and reopen
- Pull requests: discussion, file diffs, comments, close, merge / squash / rebase
- Commit history with diffs
- Releases, GitHub Actions runs, notifications

### Discovery
- Explore all public repositories: filter by language and time range, sort by stars, forks or activity
- Search repositories, users and code
- Profiles, starred repositories, follow and unfollow

### Account
- Profile editor: name, bio, company, location, website, public email
- Create, fork, star and delete repositories
- Gists: list, view, create, delete

### Design
- Material 3 with Material You accents (Android 12+)
- GitHub-dark by default; light and system themes available
- Navigation drawer, animated transitions, pull-to-refresh, paginated lists

### Privacy and security
- OAuth and Personal Access Tokens are stored encrypted with Android Keystore (AES-GCM)
- GitHub API requests go to `api.github.com`; device authorization uses `github.com`
- No analytics, no trackers, no ads, no own backend
- Open source

<!--
## Screenshots

| Home | Repository | Editor | Explore |
|------|------------|--------|---------|
| ![](docs/shot-home.png) | ![](docs/shot-repo.png) | ![](docs/shot-editor.png) | ![](docs/shot-explore.png) |
-->

## Install

1. Download the latest `.apk` from [Releases](https://github.com/CanavarIT/GitTouch/releases).
2. Allow installation from unknown sources for your browser or file manager.
3. Install and open GitTouch.

Requirements: Android 6.0 (API 23) or newer.

Unsigned APKs cannot be installed by Android. If a release APK is published unsigned, sign it with your own key first (for example with `apksigner`, Termux or MT Manager). An update installs over an existing version only if both builds are signed with the same key.

## Sign in

GitTouch supports GitHub OAuth Device Flow and Personal Access Tokens. OAuth is the recommended option for the APK because users authorize GitTouch directly without creating or pasting a PAT.

To enable OAuth for your build:

1. Register an OAuth App in GitHub **Settings → Developer settings → OAuth Apps**, then enable **Device Flow** in that app's settings.
2. Set its Client ID as `githubOAuthClientId` in your user-level `~/.gradle/gradle.properties`, or as the `GITHUB_OAUTH_CLIENT_ID` environment variable when building. The Client ID is public; do not put an OAuth client secret in the APK.
3. Build and install the app. Tap **Continue with GitHub**, enter the displayed code on GitHub, and approve access.

Device Flow requests the scopes `repo`, `user`, `gist`, `notifications`, `workflow`, `delete_repo`, and `read:org` to support the app's account features. For builds from GitHub Actions, set the repository variable `GITHUB_OAUTH_CLIENT_ID`; the workflow also accepts `GH_OAUTH_CLIENT_ID`. Builds without either variable keep OAuth sign-in disabled.

PAT sign-in remains available as a fallback. Create a token from GitTouch or at [github.com/settings/tokens/new](https://github.com/settings/tokens/new), grant only the permissions you need, and paste it into the app. Revoke tokens at any time in GitHub settings.

## Build from source

GitHub Actions builds a debug APK for each push and pull request. Download the `GitTouch-debug-apk` artifact from the completed **Build APK** workflow run.

```bash
git clone https://github.com/CanavarIT/GitTouch.git
cd GitTouch
./gradlew -PgithubOAuthClientId=YOUR_OAUTH_APP_CLIENT_ID assembleDebug
# output: app/build/outputs/apk/debug/app-debug.apk
```

Requirements: JDK 17, Android SDK (compileSdk 36).
When building on a device with limited memory, lower `-Xmx` in `gradle.properties`.

## Tech stack

| Layer | Choice |
|-------|--------|
| Language | Kotlin 2.1 |
| UI | Jetpack Compose, Material 3, Material Icons Extended |
| Navigation | Navigation Compose |
| Networking | OkHttp, kotlinx.serialization (GitHub REST API) |
| Images | Coil |
| Markdown | Markwon |
| Async | Kotlin Coroutines |
| Secrets | Android Keystore |

```
app/src/main/kotlin/git/touch
  data/      GitHub API client, models, session, downloader
  ui/
    common/  shared components, markdown, diff, highlighter
    screens/ repositories, code, editor, issues and PRs, profile
    theme/   Material 3 and GitHub-dark theme
  util/
```

## Roadmap

- [ ] Open github.com links directly in GitTouch
- [ ] Create pull requests and inline review comments
- [ ] Followers and following lists
- [ ] Offline cache for recent repositories
- [ ] Background notifications
- [ ] Clone repositories to the device
- [ ] Multiple accounts
- [ ] Side-by-side diffs on tablets

Suggestions and bug reports: [open an issue](https://github.com/CanavarIT/GitTouch/issues).

## Contributing

1. Fork the repository and create a branch: `git checkout -b feature/name`
2. Commit and push your changes
3. Open a pull request

## Disclaimer

GitTouch is an unofficial third-party client. It is not affiliated with, endorsed by, or sponsored by GitHub, Inc. "GitHub" and the Octocat logo are trademarks of GitHub, Inc.

## License

Released under the [MIT License](LICENSE).

<div align="center">

Author: [CanavarIT](https://github.com/CanavarIT)

</div>
