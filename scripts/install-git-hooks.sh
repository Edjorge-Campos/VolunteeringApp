#!/usr/bin/env bash
set -euo pipefail

REPO_ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
chmod +x "$REPO_ROOT/scripts/git-hooks/pre-commit"
git -C "$REPO_ROOT" config core.hooksPath scripts/git-hooks
echo "Git hooks de segurança ativados em: scripts/git-hooks"
