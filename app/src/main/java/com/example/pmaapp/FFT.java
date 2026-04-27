package com.example.pmaapp;

public class FFT {

    public static void fft(double[] real, double[] imag) {
        int n = real.length;

        // Bit-reversal permutation
        for (int i = 1, j = 0; i < n; i++) {
            int bit = n >> 1;
            for (; (j & bit) != 0; bit >>= 1) j ^= bit;
            j ^= bit;
            if (i < j) {
                double tmp = real[i]; real[i] = real[j]; real[j] = tmp;
                tmp = imag[i]; imag[i] = imag[j]; imag[j] = tmp;
            }
        }

        // FFT butterfly operations
        for (int len = 2; len <= n; len <<= 1) {
            double angle = -2 * Math.PI / len;
            double wRe = Math.cos(angle);
            double wIm = Math.sin(angle);
            for (int i = 0; i < n; i += len) {
                double curRe = 1, curIm = 0;
                for (int j = 0; j < len / 2; j++) {
                    double uRe = real[i + j];
                    double uIm = imag[i + j];
                    double vRe = real[i + j + len/2] * curRe - imag[i + j + len/2] * curIm;
                    double vIm = real[i + j + len/2] * curIm + imag[i + j + len/2] * curRe;
                    real[i + j]         = uRe + vRe;
                    imag[i + j]         = uIm + vIm;
                    real[i + j + len/2] = uRe - vRe;
                    imag[i + j + len/2] = uIm - vIm;
                    double nextRe = curRe * wRe - curIm * wIm;
                    double nextIm = curRe * wIm + curIm * wRe;
                    curRe = nextRe;
                    curIm = nextIm;
                }
            }
        }
    }
}