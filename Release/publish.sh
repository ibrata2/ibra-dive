#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
tag="v$(cat Release/version.txt)"
[[ "$tag" =~ ^v[0-9]+\.[0-9]+\.[0-9]+$ ]]
repo=ibrata2/ibra-dive
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
(cd Preview && sha256sum -c SHA256SUMS)
cp Preview/*.apk build/desktop/*.zip "$out/"
git archive --format=zip -o "$out/Ibra-Dive-iPhone-Source.zip" "${GITHUB_SHA:-HEAD}" iOS Tools Docs Tests Makefile LICENSE NOTICE README.md UPSTREAM.md
(cd "$out"; sha256sum *.zip *.apk > SHA256SUMS.txt)
notes="$out/notes.md"
cat > "$notes" <<END
## Ibra Dive $tag

اضغط على اسم جهازك للتنزيل. ثبّت نفس نوع النسخة السابقة عند التحديث.

| الجهاز المناسب | الملف |
|---|---|
END
files=()
while IFS=$'\t' read -r file label; do
 test -s "$out/$file"
 echo "| [$label](https://github.com/$repo/releases/download/$tag/$file) | $file |" >> "$notes"
 files+=("$out/$file#$label — $file")
done < Release/assets.tsv
cat >>"$notes" <<'END'

**البحث عن تحديث** يعرض النسخة الحالية. إذا كان المستودع خاصاً افتح آخر إصدار بحساب GitHub المخوّل وقارن الرقم يدوياً.

نسخ تجريبية بأوامر محددة. أندرويد 5 فأحدث مع دعم APK. توقيع أندرويد تجريبي. تطبيقات سطح المكتب بدون توقيع ناشر وتفتح واجهة محلية بالمتصفح. لا يوجد IPA موقّع. استخدم شاشة السيارة عند الركن فقط.
END
if [[ "${1:-}" == --check ]]; then cat "$notes"; exit; fi
gh release create "$tag" --repo "$repo" --target "$GITHUB_SHA" --title "Ibra Dive $tag" --notes-file "$notes" --latest "${files[@]}"
gh release view "$tag" --repo "$repo" --json assets --jq '.assets[].name' | sort > "$out/actual"
cut -f1 Release/assets.tsv | sort | diff - "$out/actual"
