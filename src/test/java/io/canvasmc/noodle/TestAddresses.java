package io.canvasmc.noodle;

import java.util.concurrent.atomic.AtomicInteger;

/**
 * Client addresses for the {@code X-Forwarded-For} header. Limits are counted per address and the tests share one
 * Noodle, so each test comes from an address of its own.
 */
public final class TestAddresses {

    public static final String HEADER = "X-Forwarded-For";
    private static final AtomicInteger NEXT = new AtomicInteger();

    private TestAddresses() {
    }

    public static String next() {
        final int number = NEXT.incrementAndGet();
        return "10." + (number >> 16 & 0xFF) + "." + (number >> 8 & 0xFF) + "." + (number & 0xFF);
    }

}
