#!/usr/bin/env bash
# Rebuilds the Lyn browser core into liborbit_core.so for every packaged ABI.
#
#   LYN_BIN=$HOME/lyn-lang/lyn LYN_SRC=$HOME/lyn-lang ANDROID_NDK_HOME=$HOME/android-ndk ./scripts/build-lyn-core.sh
#
# The generated C99 translation unit, the Lyn runtime and the per-ABI shared
# libraries are all committed, so a normal Gradle build never needs the Lyn
# compiler or the NDK.
set -euo pipefail

repo_root="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
lyn_bin="${LYN_BIN:-lyn}"
lyn_src="${LYN_SRC:-$repo_root/../lyn-lang}"
ndk="${ANDROID_NDK_HOME:-${ANDROID_NDK_ROOT:-}}"
api="${LYN_ANDROID_API:-26}"

source_file="$repo_root/lyn/src/orbit_core.lyn"
cpp_dir="$repo_root/app/src/main/cpp/lyn"
jni_libs="$repo_root/app/src/main/jniLibs"

if [[ ! -x "$lyn_bin" ]] && ! command -v "$lyn_bin" >/dev/null 2>&1; then
  echo "lyn compiler not found: set LYN_BIN to the compiled lyn binary" >&2
  exit 1
fi
if [[ -z "$ndk" || ! -d "$ndk" ]]; then
  echo "Android NDK not found: set ANDROID_NDK_HOME" >&2
  exit 1
fi

echo "==> verifying contracts"
"$lyn_bin" verify "$source_file"
"$lyn_bin" test "$source_file"

echo "==> emitting C99"
mkdir -p "$cpp_dir/generated" "$cpp_dir/runtime"
"$lyn_bin" build "$source_file" --emit-c "$cpp_dir/generated/orbit_core.c"
cp "$lyn_src/runtime/lyn_runtime.h" "$lyn_src/runtime/rt_core.c" "$lyn_src/runtime/rt_json.c" "$cpp_dir/runtime/"

toolchain="$ndk/toolchains/llvm/prebuilt/linux-x86_64/bin"
export PATH="$toolchain:$PATH"

declare -A targets=(
  [arm64-v8a]="aarch64-linux-android$api"
  [armeabi-v7a]="armv7a-linux-androideabi$api"
  [x86]="i686-linux-android$api"
  [x86_64]="x86_64-linux-android$api"
)

for abi in "${!targets[@]}"; do
  triple="${targets[$abi]}"
  mkdir -p "$jni_libs/$abi"
  echo "==> building $abi ($triple)"
  "$toolchain/${triple}-clang" \
    -std=c11 -D_GNU_SOURCE -O2 -fPIC -shared \
    -Wno-parentheses-equality \
    -Wl,-z,max-page-size=16384 \
    -I "$cpp_dir" -I "$cpp_dir/runtime" \
    -o "$jni_libs/$abi/liborbit_core.so" \
    "$cpp_dir/orbit_core_jni.c" "$cpp_dir/runtime/rt_core.c" "$cpp_dir/runtime/rt_json.c" \
    -lm
done

echo "==> done"
