#ifndef RETROWIN_BOX86_ANDROID_MATH_COMPAT_H
#define RETROWIN_BOX86_ANDROID_MATH_COMPAT_H

#include <math.h>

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

/* Android's 32-bit ABI uses 64-bit off_t for app-facing file APIs. */
#ifndef fopen64
#define fopen64 fopen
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
