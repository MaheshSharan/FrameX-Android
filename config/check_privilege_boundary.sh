#!/bin/sh
# ShizukuManager may only be used inside privilege/ and shizuku/.
cd "$(dirname "$0")/.." || exit 1
if grep -rIl --include='*.kt' 'ShizukuManager' app/src/main \
        | grep -v -e '/privilege/' -e '/shizuku/'; then
    echo "ShizukuManager may only be used inside privilege/ and shizuku/" >&2
    exit 1
fi
