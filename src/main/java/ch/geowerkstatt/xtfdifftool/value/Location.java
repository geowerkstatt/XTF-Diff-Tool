package ch.geowerkstatt.xtfdifftool.value;

import ch.interlis.iox_j.wkb.Iox2wkb;
import ch.interlis.iox_j.wkb.WKBConstants;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * The location of a geometry or of a change in each {@link LocationKind}, {@code null} for a kind that was not asked for.
 * A {@link ValueFactory} computes a kind for all its geometries or for none.
 *
 * @param approximated the location for a map as WKT, see {@link LocationKind#APPROXIMATED}
 * @param exact        the exact location as hex WKB, see {@link LocationKind#EXACT}
 */
public record Location(String approximated, String exact) {
    /**
     * Combines the given locations into the location of one change.
     *
     * @param locations the locations of the geometries
     * @return {@code null} without a location, the location itself for one, a {@code GEOMETRYCOLLECTION} for several
     */
    public static Location combine(Stream<Location> locations) {
        var all = locations.toList();
        return switch (all.size()) {
            case 0 -> null;
            case 1 -> all.getFirst();
            default -> new Location(combineApproximated(all), combineExact(all));
        };
    }

    private static String combineApproximated(List<Location> locations) {
        if (locations.getFirst().approximated() == null) {
            return null;
        }

        return locations.stream().map(Location::approximated).collect(Collectors.joining(", ", "GEOMETRYCOLLECTION (", ")"));
    }

    // A WKB GEOMETRYCOLLECTION is a header with byte order, type and number of parts, followed by the parts as they are.
    private static String combineExact(List<Location> locations) {
        if (locations.getFirst().exact() == null) {
            return null;
        }

        var header = ByteBuffer.allocate(Byte.BYTES + Integer.BYTES + Integer.BYTES)
                .order(ByteOrder.LITTLE_ENDIAN)
                .put((byte) WKBConstants.wkbNDR)
                .putInt(WKBConstants.wkbGeometryCollection)
                .putInt(locations.size());
        return Iox2wkb.bytesToHex(header.array()) + locations.stream().map(Location::exact).collect(Collectors.joining());
    }
}
