# EWFGit

Android Studio starter project for the EWFGit GitHub manager UI.

## Open
Open this folder in Android Studio. Use JDK 17 and Android SDK 35.
The project uses Android Gradle Plugin 8.7.3 and Gradle 8.9.

## Current state
This is a UI prototype. It includes the initial pink theme, collapsible sections,
repository/file selection mockups, compact action rows, and a text report preview.
It does NOT yet connect to GitHub or execute remote repository operations.
Do not enter a real Personal Access Token in this prototype.

## Requirements ledger

### Implemented in this starter
- EWFGit project identity and Android app shell.
- Very light dusty-pink background.
- Compact action rows with 48dp minimum button height.
- My Projects (All), List .txt, and repository selection mockup.
- File/folder list mockup with individual checkboxes.
- Delete selection confirmation warning.
- Collapsible Create Project, Download Version/Build, imports, and GitHub setup panels.
- Basic search field mockups.

### Not implemented yet
- Real GitHub OAuth / Personal Access Token authentication and secure storage.
- Loading the authenticated user's real public/private repositories.
- Real global GitHub search and per-repository content search.
- Actual create/delete/replace/rename/add/download operations.
- Commit history, releases, Actions artifacts, and downloading historical builds.
- Device folder upload and Google Drive / OneDrive / second cloud provider integration.
- Live repository metadata and meaningful per-repository report data.

### Partial / needs testing
- Layout adapts through Android LinearLayouts and ScrollView; test on the target phone.
- Button target height is 48dp (Android density-independent pixels), not literal 48 physical px.
- The mock repository and file lists are sample data only.
- Build has not been run in this environment; verify `:app:assembleDebug` in Android Studio.
