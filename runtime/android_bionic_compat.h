#ifndef RETROWIN_BOX86_ANDROID_MATH_COMPAT_H
#define RETROWIN_BOX86_ANDROID_MATH_COMPAT_H

/* Enable GNU declarations before this forced-include header pulls system headers. */
#ifndef _GNU_SOURCE
#define _GNU_SOURCE
#endif

#include <math.h>
#include <complex.h>
#include <dlfcn.h>
#include <errno.h>
#include <sched.h>
#include <elf.h>
#include <spawn.h>
#include <sys/types.h>

/*
 * Bionic exposes the standard isinf/isnan functions. Converting a float to
 * double is exact, so these wrappers preserve the intended classification.
 */
#ifndef isinff
#define isinff(value) isinf((double)(value))
#endif

#ifndef isnanf
#define isnanf(value) isnan((double)(value))
#endif

/* SHT_CHECKSUM is a standard GNU/Solaris ELF section type omitted by Bionic. */
#ifndef SHT_CHECKSUM
#define SHT_CHECKSUM 0x6ffffff8
#endif


/*
 * Bionic intentionally omits System V IPC. Keep Box86's wrapper symbols
 * buildable, but report the POSIX libc error convention (-1 + errno), not
 * a raw negative kernel errno.
 */
#ifndef semget
static inline int retrowin_android_semget(int key, int count, int flags) {
    (void)key;
    (void)count;
    (void)flags;
    errno = ENOSYS;
    return -1;
}
#define semget(key, count, flags) \
    retrowin_android_semget((key), (count), (flags))
#endif

#ifndef semctl
static inline int retrowin_android_semctl(int semid, int semnum, int cmd, ...) {
    (void)semid;
    (void)semnum;
    (void)cmd;
    errno = ENOSYS;
    return -1;
}
#define semctl retrowin_android_semctl
#endif

/*
 * Bionic added posix_spawnp in API 28. RetroWin targets API 23, so resolve it
 * at runtime instead of creating an API-28 link-time dependency. On older
 * Android releases Box86 receives the standard posix_spawn error code.
 */
#if defined(__ANDROID__) && defined(__ANDROID_API__) && (__ANDROID_API__ < 28)
static inline int posix_spawnp(pid_t *pid, const char *file,
                               const posix_spawn_file_actions_t *actions,
                               const posix_spawnattr_t *attrp,
                               char *const argv[], char *const envp[]) {
    typedef int (*retrowin_spawnp_fn)(
        pid_t *, const char *, const posix_spawn_file_actions_t *,
        const posix_spawnattr_t *, char *const [], char *const []);
    retrowin_spawnp_fn native_spawnp =
        (retrowin_spawnp_fn)dlsym(RTLD_DEFAULT, "posix_spawnp");
    if (native_spawnp) {
        return native_spawnp(pid, file, actions, attrp, argv, envp);
    }
    return ENOSYS;
}
#endif

/*
 * Android API 21+ uses 64-bit off_t for 32-bit app-facing file APIs. Map the
 * glibc large-file aliases used by Box86 to the corresponding Bionic APIs.
 */
#ifndef fopen64
#define fopen64 fopen
#endif

#ifndef fseeko64
#define fseeko64 fseeko
#endif

/*
 * Bionic does not expose GNU dlvsym() symbol-version lookup. Android system
 * libraries do not use GNU symbol versions, so dlsym() is the appropriate
 * fallback for Box86's optional versioned lookup of host libraries.
 */
#ifndef dlvsym
static inline void *retrowin_android_dlvsym(void *handle,
                                           const char *symbol,
                                           const char *version) {
    (void)version;
    return dlsym(handle, symbol);
}
#define dlvsym(handle, symbol, version) \
    retrowin_android_dlvsym((handle), (symbol), (version))
#endif

/*
 * glibc provides sincos(), while Android Bionic does not expose it in the
 * NDK math header. Box86 uses it for x87 FSINCOS; compute both results using
 * the standard Bionic math functions when the combined function is absent.
 */
#ifndef sincos
static inline void retrowin_android_sincos(double value,
                                           double *sin_result,
                                           double *cos_result) {
    *sin_result = sin(value);
    *cos_result = cos(value);
}
#define sincos(value, sin_result, cos_result) \
    retrowin_android_sincos((value), (sin_result), (cos_result))
#endif

#endif
