#!/usr/bin/env bash
# Syncs compiled Android `.so` libraries and generated Kotlin UniFFI bindings
# from the sibling `folio-pulse` repository into `app/src/main/`.

set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
ANDROID_ROOT="$(cd "${SCRIPT_DIR}/.." && pwd)"
DEFAULT_CORE_REPO="$(cd "${ANDROID_ROOT}/.." && pwd)/folio-pulse"
if [[ ! -d "${DEFAULT_CORE_REPO}" && -d "$(cd "${ANDROID_ROOT}/../.." && pwd)/folio-pulse" ]]; then
    DEFAULT_CORE_REPO="$(cd "${ANDROID_ROOT}/../.." && pwd)/folio-pulse"
fi

CORE_REPO="${FOLIO_PULSE_REPO:-${DEFAULT_CORE_REPO}}"
RUN_BUILD=0
PROFILE="release"
TARGETS_CSV="arm64-v8a,x86_64"
ABIS=(arm64-v8a x86_64)
LIB_NAME="libfolio_pulse_uniffi.so"
KOTLIN_REL_PATH="uniffi/folio_pulse_uniffi/folio_pulse_uniffi.kt"

log() { printf '[sync-uniffi] %s\n' "$*"; }
die() { printf '[sync-uniffi] ERROR: %s\n' "$*" >&2; exit 1; }

usage() {
    cat <<'EOF'
Usage: scripts/sync-uniffi-bindings.sh [OPTIONS]

Copy (and optionally rebuild) UniFFI `.so` libraries and Kotlin bindings from
the sibling `folio-pulse` repository into `app/src/main/`.

Options:
  --core-repo <path>         Path to `folio-pulse` repo (default: sibling folio-pulse)
  --build                    Run `scripts/build-android-uniffi.sh` in `folio-pulse` first
  --profile <release|debug>  Cargo profile when --build is set (default: release)
  --targets <csv>            Comma-separated ABIs (default: arm64-v8a,x86_64)
  -h, --help                 Show this help message and exit
EOF
}

parse_args() {
    while [[ $# -gt 0 ]]; do
        case "$1" in
            --core-repo) [[ $# -ge 2 ]] || die "--core-repo requires a value."; CORE_REPO="$2"; shift 2 ;;
            --build)     RUN_BUILD=1; shift ;;
            --profile)   [[ $# -ge 2 ]] || die "--profile requires a value."; PROFILE="$2"; shift 2 ;;
            --targets)   [[ $# -ge 2 ]] || die "--targets requires a value."; TARGETS_CSV="$2"; shift 2 ;;
            -h|--help)   usage; exit 0 ;;
            *)           die "Unknown argument '$1'. Run with --help for usage." ;;
        esac
    done

    IFS=',' read -r -a ABIS <<< "${TARGETS_CSV}"
    [[ ${#ABIS[@]} -gt 0 ]] || die "No ABIs specified via --targets."
}

main() {
    parse_args "$@"
    [[ -d "${CORE_REPO}" ]] || die "folio-pulse repository not found at '${CORE_REPO}'. Pass --core-repo <path>."

    local build_script="${CORE_REPO}/scripts/build-android-uniffi.sh"
    local src_out="${CORE_REPO}/target/android-uniffi"

    if (( RUN_BUILD == 1 )); then
        [[ -x "${build_script}" ]] || die "Missing executable build script: ${build_script}"
        log "Running ${build_script} (--profile ${PROFILE} --targets ${TARGETS_CSV})..."
        "${build_script}" --profile "${PROFILE}" --targets "${TARGETS_CSV}"
    fi

    local src_kt="${src_out}/kotlin/${KOTLIN_REL_PATH}"
    [[ -s "${src_kt}" ]] || die "Missing generated Kotlin bindings at ${src_kt}. Re-run with --build."

    local dst_jnilibs="${ANDROID_ROOT}/app/src/main/jniLibs"
    local dst_kt="${ANDROID_ROOT}/app/src/main/java/${KOTLIN_REL_PATH}"

    mkdir -p "$(dirname "${dst_kt}")"
    cp -f "${src_kt}" "${dst_kt}"
    log "Copied Kotlin bindings -> ${dst_kt}"

    local abi src_so dst_dir
    for abi in "${ABIS[@]}"; do
        abi="${abi//[[:space:]]/}"
        [[ -n "${abi}" ]] || continue
        src_so="${src_out}/jniLibs/${abi}/${LIB_NAME}"
        [[ -s "${src_so}" ]] || die "Missing native library at ${src_so}. Re-run with --build."
        dst_dir="${dst_jnilibs}/${abi}"
        mkdir -p "${dst_dir}"
        cp -f "${src_so}" "${dst_dir}/${LIB_NAME}"
        log "Copied ${abi} library -> ${dst_dir}/${LIB_NAME}"
    done

    log "UniFFI sync complete."
}

main "$@"
