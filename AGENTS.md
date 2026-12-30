# Project workflow

Repository: `Janset01/SmartPantryChef`. Use the local Git and GitHub CLI commands.

## Menü defteri

- Menü veya sayfa çalışmasına başlarken `docs/MENU_DEFTERI.md` içindeki ilgili bölümü oku. Kullanıcı bir değişiklik istediğinde, ertelediğinde veya iptal ettiğinde aynı bölümdeki durumu güncelle.
- Bekleyen isteği sayfa, etkilenen bölüm, beklenen davranış ve amacıyla yaz. Karar verilmemiş önerileri yapılacak işlerden ayrı tut. İstenen değişikliği henüz uygulanmış gibi gösterme.
- Değişiklik tamamlanınca eski anlatımı güncel davranışla değiştir ve bekleyen maddeyi kaldır. Defterin başındaki özeti de güncelle. Hata geçmişi, deneme sayısı ve günlük ekleme. Defter güncellemesini ilgili değişiklikle aynı commit'e dahil et.

## Before each update

- Check the current Git branch, full `git status`, configured origin and tracking branch.
- Fetch origin to check GitHub updates before editing. Compare the local branch with its origin tracking branch and report any divergence or unexpected branch mismatch before proceeding.
- Preserve existing local changes and unpushed commits. Do not delete changes, reset the working tree, or switch branches in a way that loses work.

## Development and verification

- Implement the requested development directly in the project files and keep changes within the requested scope.
- Run the relevant Gradle build and checks. When an Android emulator is available, install and launch the app and test the affected user flows.
- Investigate and fix issues caused by the update, then repeat the relevant checks. Report unrelated issues separately.
- Review the changed files and final diff for unintended changes and secrets before committing. Do not report an unperformed or failed test as successful.

## GitHub synchronization

- The user wants completed project updates saved as new Git commits and pushed to GitHub as part of each update.
- After making changes, run the relevant checks, review the diff for secrets and unintended files, create a descriptive commit, and push the current working branch to its origin tracking branch.
- Keep each completed update in a new commit; do not amend or force-push unless explicitly requested.
- Preserve unrelated user changes. Do not commit credentials, local machine configuration, or generated build artifacts.
- Verify the push by comparing the local commit ID with the origin tracking branch on GitHub.
- Report the changes, test results, changed files, branch, commit ID and push verification. Handle Git synchronization directly; do not give the user a git pull command.
- If checks or pushing fail, explain the issue and do not claim synchronization succeeded.
- This standing authorization covers committing and pushing updates; merging into another branch or deploying is a separate action unless requested.
- Do not merge into `main`, discard existing changes, or force-push without explicit authorization for that action.
