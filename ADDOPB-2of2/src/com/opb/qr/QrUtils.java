package com.opb.qr;

/** Null-check helper replacing java.util.Objects (not on Android 2.3). */
final class QrUtils {
    private QrUtils() {
    }

    static <T> T requireNonNull(T obj) {
        if (obj == null) {
            throw new NullPointerException();
        }
        return obj;
    }
}