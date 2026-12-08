package ch.geowerkstatt.xtfdifftool.value;

import ch.ehi.basics.types.OutParam;
import ch.geowerkstatt.xtfdifftool.diff.ValueType;
import ch.interlis.ili2c.metamodel.CoordType;
import ch.interlis.ili2c.metamodel.MultiCoordType;
import ch.interlis.ili2c.metamodel.MultiPolylineType;
import ch.interlis.ili2c.metamodel.MultiSurfaceOrAreaType;
import ch.interlis.ili2c.metamodel.PolylineType;
import ch.interlis.ili2c.metamodel.SurfaceOrAreaType;
import ch.interlis.ili2c.metamodel.Type;
import ch.interlis.iom.IomObject;
import ch.interlis.iom_j.itf.impl.jtsext.geom.JtsextGeometryFactory;
import ch.interlis.iom_j.itf.impl.jtsext.io.WKTWriterJtsext;
import ch.interlis.iox.IoxException;
import ch.interlis.iox_j.jts.Iox2jts;
import ch.interlis.iox_j.jts.Iox2jtsException;
import ch.interlis.iox_j.jts.Iox2jtsext;
import ch.interlis.iox_j.logging.LogEventFactory;
import ch.interlis.iox_j.wkb.Iox2wkb;
import ch.interlis.iox_j.wkb.Iox2wkbException;
import com.fasterxml.jackson.annotation.JsonValue;
import com.vividsolutions.jts.geom.CoordinateFilter;
import com.vividsolutions.jts.geom.Geometry;
import com.vividsolutions.jts.geom.GeometryFactory;
import com.vividsolutions.jts.geom.PrecisionModel;
import com.vividsolutions.jts.io.WKTWriter;
import org.jspecify.annotations.NonNull;
import tools.jackson.databind.ObjectMapper;

import java.nio.ByteOrder;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;

public final class GeometryValue implements Value {
    private static final double LOCATION_ARC_TOLERANCE = 0.01;
    private static final PrecisionModel LOCATION_PRECISION = new PrecisionModel(1000);
    private static final GeometryFactory LOCATION_FACTORY = new GeometryFactory(LOCATION_PRECISION);

    // The exact location keeps arcs as arcs and splits a boundary that touches itself into valid rings, as ili2gpkg does by default.
    private static final boolean EXACT_AS_CURVES = true;
    private static final boolean EXACT_REPAIR_TOUCHING_LINES = true;

    @JsonValue
    private final String wktValue;
    private final Location location;

    GeometryValue(String wktValue, Location location) {
        this.wktValue = wktValue;
        this.location = location;
    }

    /**
     * Create a {@link GeometryValue} from an {@link IomObject} attribute.
     * @see ValueFactory.CreateValue#createValue(IomObject, String, Integer, Type, ValueFactory) ValueFactory.CreateValue
     */
    public static Optional<GeometryValue> createValue(IomObject obj, String attributeName, Integer index, Type type, ValueFactory factory) {
        var geometryObject = obj.getattrobj(attributeName, index == null ? 0 : index);

        try {
            var conversion = convert(geometryObject, type);
            if (conversion == null) {
                return Optional.empty();
            }

            var wktValue = new WKTWriterJtsext(3).write(conversion.value());
            return Optional.of(new GeometryValue(wktValue, locate(conversion, factory.locationKinds())));
        } catch (IoxException | Iox2jtsException | Iox2wkbException e) {
            throw new RuntimeException(e);
        }
    }

    // Value and locations side by side per type, so they cannot drift apart. The value stays exact, the location
    // approximates arcs within the tolerance, the exact location keeps them. A point has no arc, so its value is its location.
    private static Conversion convert(IomObject geometryObject, Type type) throws IoxException, Iox2jtsException {
        return switch (type.resolveAliases()) {
            case MultiCoordType _ -> Conversion.point(
                    Iox2jts.multicoord2JTS(geometryObject),
                    writer -> writer.multicoord2wkb(geometryObject));
            case CoordType _ -> Conversion.point(
                    (new JtsextGeometryFactory()).createPoint(Iox2jtsext.coord2JTS(geometryObject)),
                    writer -> writer.coord2wkb(geometryObject));
            case PolylineType _ -> new Conversion(
                    Iox2jtsext.polyline2JTS(geometryObject, false, 0),
                    () -> Iox2jts.polyline2JTSlineString(geometryObject, false, LOCATION_ARC_TOLERANCE),
                    writer -> writer.polyline2wkb(geometryObject, false, EXACT_AS_CURVES, 0));
            case MultiPolylineType _ -> new Conversion(
                    Iox2jts.multipolyline2JTS(geometryObject, 0),
                    () -> Iox2jts.multipolyline2JTS(geometryObject, LOCATION_ARC_TOLERANCE),
                    writer -> writer.multiline2wkb(geometryObject, EXACT_AS_CURVES, 0));
            case SurfaceOrAreaType _ -> new Conversion(
                    Iox2jtsext.surface2JTS(geometryObject, 0),
                    () -> Iox2jts.surface2JTS(geometryObject, LOCATION_ARC_TOLERANCE),
                    writer -> writer.surface2wkb(geometryObject, EXACT_AS_CURVES, 0, EXACT_REPAIR_TOUCHING_LINES));
            case MultiSurfaceOrAreaType _ -> new Conversion(
                    Iox2jtsext.multisurface2JTS(geometryObject, 0, new OutParam<>(), new LogEventFactory(), 0.0, "warning"),
                    () -> Iox2jts.multisurface2JTS(geometryObject, LOCATION_ARC_TOLERANCE, 0),
                    writer -> writer.multisurface2wkb(geometryObject, EXACT_AS_CURVES, 0, EXACT_REPAIR_TOUCHING_LINES));
            case null, default -> null;
        };
    }

    // Only the asked kinds of location are computed, and none without a kind.
    private static Location locate(Conversion conversion, Set<LocationKind> locationKinds) throws IoxException, Iox2jtsException, Iox2wkbException {
        if (locationKinds.isEmpty()) {
            return null;
        }

        return new Location(
                locationKinds.contains(LocationKind.APPROXIMATED) ? writeLocation(conversion.location().convert()) : null,
                locationKinds.contains(LocationKind.EXACT) ? writeExactLocation(conversion.exactLocation()) : null);
    }

    // The location as a simple feature every map reads: in 2D, rounded to mm.
    private static String writeLocation(Geometry geometry) {
        var rounded = LOCATION_FACTORY.createGeometry(geometry);
        rounded.apply((CoordinateFilter) LOCATION_PRECISION::makePrecise);
        rounded.geometryChanged();
        return new WKTWriter().write(rounded);
    }

    // ISO WKB, not the EWKB of the shorter constructors. A fresh writer per geometry: a reused one wrote a MULTISURFACE as CURVEPOLYGON.
    private static String writeExactLocation(ExactLocationConversion conversion) throws Iox2wkbException {
        var writer = new Iox2wkb(2, ByteOrder.LITTLE_ENDIAN, false);
        return Iox2wkb.bytesToHex(conversion.write(writer));
    }

    /**
     * The exact geometry of a value and how to get its locations, which only run when the locations are wanted.
     *
     * @param value         the exact geometry, written as the value
     * @param location      the conversion for the location
     * @param exactLocation the conversion for the exact location
     */
    private record Conversion(Geometry value, LocationConversion location, ExactLocationConversion exactLocation) {
        static Conversion point(Geometry geometry, ExactLocationConversion exactLocation) {
            return new Conversion(geometry, () -> geometry, exactLocation);
        }
    }

    /**
     * Converts a geometry for its location, with the checked exceptions of the iox-ili conversions.
     */
    @FunctionalInterface
    private interface LocationConversion {
        Geometry convert() throws IoxException, Iox2jtsException;
    }

    /**
     * Writes the exact location of a geometry as WKB, with the checked exception of the iox-ili WKB writer.
     */
    @FunctionalInterface
    private interface ExactLocationConversion {
        byte[] write(Iox2wkb writer) throws Iox2wkbException;
    }

    @Override
    public Stream<Location> getLocations() {
        return Stream.ofNullable(location);
    }

    @Override
    public int compareTo(@NonNull Value o) {
        if (!(o instanceof GeometryValue otherCoord)) {
            throw new IllegalStateException("Cannot compare " + this.getClass().getSimpleName() + " with " + o.getClass().getSimpleName());
        }

        return wktValue.compareTo(otherCoord.wktValue);
    }

    @Override
    public ValueType getValueType() {
        return ValueType.GEOMETRY;
    }

    @Override
    public String toString() {
        return new ObjectMapper().writeValueAsString(this);
    }
}
