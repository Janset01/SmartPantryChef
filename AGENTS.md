# Project workflow

## GitHub synchronization

- The user wants completed project updates saved as new Git commits and pushed to GitHub as part of each update.
- After making changes, run the relevant checks, review the diff for secrets and unintended files, create a descriptive commit, and push the current working branch to its origin tracking branch.
- Keep each completed update in a new commit; do not amend or force-push unless explicitly requested.
- Preserve unrelated user changes. Do not commit credentials, local machine configuration, or generated build artifacts.
- Report the branch, commit ID, and push result. If checks or pushing fail, explain the issue and do not claim synchronization succeeded.
- This standing authorization covers committing and pushing updates; merging into another branch or deploying is a separate action unless requested.
