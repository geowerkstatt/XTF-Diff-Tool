package ch.geowerkstatt.xtfdifftool;

import java.math.BigDecimal;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.function.Supplier;

public final class WkbHelper {

    private WkbHelper() {
    }

    /**
     * Reads hex WKB in 2D, as an exact location holds it, into a text like WKT that also names the type of every part,
     * so that a test shows the structure of the WKB and not only its shape.
     */
    public static String toText(String hexWkb) {
        if (hexWkb == null) {
            return null;
        }

        var buffer = ByteBuffer.wrap(HexFormat.of().parseHex(hexWkb));
        var text = readGeometry(buffer);
        if (buffer.hasRemaining()) {
            throw new IllegalArgumentException("WKB has " + buffer.remaining() + " bytes after the geometry");
        }

        return text;
    }

    private static String readGeometry(ByteBuffer buffer) {
        buffer.order(buffer.get() == 1 ? ByteOrder.LITTLE_ENDIAN : ByteOrder.BIG_ENDIAN);
        var type = buffer.getInt();
        return switch (type) {
            case 1 -> "POINT (" + readCoordinate(buffer) + ")";
            case 2 -> "LINESTRING " + readList(buffer, () -> readCoordinate(buffer));
            case 4 -> "MULTIPOINT " + readList(buffer, () -> readGeometry(buffer));
            case 7 -> "GEOMETRYCOLLECTION " + readList(buffer, () -> readGeometry(buffer));
            case 8 -> "CIRCULARSTRING " + readList(buffer, () -> readCoordinate(buffer));
            case 9 -> "COMPOUNDCURVE " + readList(buffer, () -> readGeometry(buffer));
            case 10 -> "CURVEPOLYGON " + readList(buffer, () -> readGeometry(buffer));
            case 11 -> "MULTICURVE " + readList(buffer, () -> readGeometry(buffer));
            case 12 -> "MULTISURFACE " + readList(buffer, () -> readGeometry(buffer));
            default -> throw new IllegalArgumentException("Unexpected WKB type " + type);
        };
    }

    private static String readList(ByteBuffer buffer, Supplier<String> readElement) {
        var count = buffer.getInt();
        List<String> elements = new ArrayList<>();
        for (var i = 0; i < count; i++) {
            elements.add(readElement.get());
        }

        return "(" + String.join(", ", elements) + ")";
    }

    private static String readCoordinate(ByteBuffer buffer) {
        return readNumber(buffer) + " " + readNumber(buffer);
    }

    private static String readNumber(ByteBuffer buffer) {
        return BigDecimal.valueOf(buffer.getDouble()).stripTrailingZeros().toPlainString();
    }
}
