#ifndef RETROWIN_BOX86_ANDROID_MATH_COMPAT_H
#define RETROWIN_BOX86_ANDROID_MATH_COMPAT_H

#include <math.h>
#include <dlfcn.h>
#include <errno.h>
#include <sched.h>
#include <elf.h>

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
 * Android does not implement System V IPC. Box86's IPC fallback maps one
 * guest shared-memory subcall to semget(); return the Linux ENOSYS result
 * rather than referencing an unavailable Bionic symbol.
 */
#ifndef semget
static inline int retrowin_android_semget(int key, int count, int flags) {
    (void)key;
    (void)count;
    (void)flags;
    return -ENOSYS;
}
#define semget(key, count, flags) \
    retrowin_android_semget((key), (count), (flags))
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
