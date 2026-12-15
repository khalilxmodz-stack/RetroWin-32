#ifndef RETROWIN_ANDROID_COMPLEX_MATH_COMPAT_H
#define RETROWIN_ANDROID_COMPLEX_MATH_COMPAT_H

/*
 * Android Bionic added clog/clogf/cpow/cpowf in API 26. RetroWin supports
 * API 23, so provide local C99-compatible implementations for Box86's
 * wrapped libm code when compiling against an older Android sysroot.
 */
#if defined(ANDROID) && defined(__ANDROID_API__) && (__ANDROID_API__ < 26)

#include <complex.h>
#include <math.h>

static inline double complex clog(double complex value) {
    const double real = creal(value);
    const double imag = cimag(value);
    return log(hypot(real, imag)) + I * atan2(imag, real);
}

static inline float complex clogf(float complex value) {
    const float real = crealf(value);
    const float imag = cimagf(value);
    return logf(hypotf(real, imag)) + I * atan2f(imag, real);
}

static inline double complex cpow(double complex base, double complex exponent) {
    const double base_real = creal(base);
    const double base_imag = cimag(base);
    const double exp_real = creal(exponent);
    const double exp_imag = cimag(exponent);

    if (base_real == 0.0 && base_imag == 0.0) {
        if (exp_real == 0.0 && exp_imag == 0.0) return 1.0 + 0.0 * I;
        if (exp_real > 0.0 && exp_imag == 0.0) return 0.0 + 0.0 * I;
    }

    const double log_radius = log(hypot(base_real, base_imag));
    const double angle = atan2(base_imag, base_real);
    const double magnitude = exp(exp_real * log_radius - exp_imag * angle);
    const double phase = exp_real * angle + exp_imag * log_radius;
    return magnitude * cos(phase) + I * (magnitude * sin(phase));
}

static inline float complex cpowf(float complex base, float complex exponent) {
    const float base_real = crealf(base);
    const float base_imag = cimagf(base);
    const float exp_real = crealf(exponent);
    const float exp_imag = cimagf(exponent);

    if (base_real == 0.0f && base_imag == 0.0f) {
        if (exp_real == 0.0f && exp_imag == 0.0f) return 1.0f + 0.0f * I;
        if (exp_real > 0.0f && exp_imag == 0.0f) return 0.0f + 0.0f * I;
    }

    const float log_radius = logf(hypotf(base_real, base_imag));
    const float angle = atan2f(base_imag, base_real);
    const float magnitude = expf(exp_real * log_radius - exp_imag * angle);
    const float phase = exp_real * angle + exp_imag * log_radius;
    return magnitude * cosf(phase) + I * (magnitude * sinf(phase));
}

#endif /* Android API < 26 */

#endif /* RETROWIN_ANDROID_COMPLEX_MATH_COMPAT_H */
