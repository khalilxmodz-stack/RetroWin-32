#ifndef RETROWIN_BOX86_ANDROID_MATH_COMPAT_H
#define RETROWIN_BOX86_ANDROID_MATH_COMPAT_H

#include <math.h>

/*
 * Bionic declares the standard isinf/isnan functions for double. The
 * conversion from float to double is exact for every IEEE-754 float value,
 * including infinities and NaNs, so these shims preserve the intended test.
 */
#ifndef isinff
#define isinff(value) isinf((double)(value))
#endif

#ifndef isnanf
#define isnanf(value) isnan((double)(value))
#endif

#endif
