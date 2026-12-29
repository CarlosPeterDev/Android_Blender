# Upstream sources

| Branch | Content | Imported at |
|---|---|---|
| `main` | Our work, with the community port merged in (full history) | ee5957e |
| `vendor/simfeo` | Mirror of github.com/simfeo/blender, tag `v5.3.0-android.20261130` | ee5957e |
| `vendor/official-android` | Mirror of github.com/blender/blender, branch `android` | 2ca6aa7 |

## Updating
Run the "Import or sync upstream" workflow with the new tag, or locally:

    git fetch https://github.com/simfeo/blender refs/tags/<tag>
    git merge FETCH_HEAD        # keep our README.md

Merge, never rebase or squash, so later merges stay small.

The Actions token cannot push commits that add or change workflow files. The
first import failed for that reason on an old Blender commit containing
`.github/workflows/stale.yml`, and the rest was pushed with a user credential.
The same will apply to any future upstream commit that touches workflows.

## Notes
- Git LFS files are pointers here. Content comes from
  projects.blender.org (see `.lfsconfig`).
- `lib/*` are submodules pinned by commit.
- Blender's `.gitignore` ignores `.github`; use `git add -f` for new workflows.
- Blender's own readme is kept as `README.blender.md`. License: GPL, see `COPYING`.
