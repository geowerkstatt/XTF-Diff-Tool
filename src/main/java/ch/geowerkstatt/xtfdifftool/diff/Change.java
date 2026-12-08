package ch.geowerkstatt.xtfdifftool.diff;

import ch.geowerkstatt.xtfdifftool.value.Location;
import ch.geowerkstatt.xtfdifftool.value.ObjectValue;
import ch.geowerkstatt.xtfdifftool.value.Value;
import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * A change detected between two XTF files.
 * Each instance represents a single change of an object, its attribute, reference or geometry.
 * @param oid Transfer ID of the object
 * @param changeType Type of change (CHANGED, ADDED, DELETED)
 * @param valueType Type of the value that changed
 * @param interlisName Fully qualified INTERLIS element name
 * @param attributePath The attribute path of the changed attribute
 * @param oldValue Old attribute value
 * @param newValue New attribute value
 * @param oldLocation Location of the change in the old state as WKT, omitted from the output when absent
 * @param newLocation Location of the change in the new state as WKT, omitted from the output when absent
 * @param oldExactLocation Exact location of the change in the old state as hex WKB, omitted from the output when absent
 * @param newExactLocation Exact location of the change in the new state as hex WKB, omitted from the output when absent
 */
public record Change(
        String oid,
        ChangeType changeType,
        ValueType valueType,
        String interlisName,
        String attributePath,
        Value oldValue,
        Value newValue,
        @JsonInclude(JsonInclude.Include.NON_NULL) String oldLocation,
        @JsonInclude(JsonInclude.Include.NON_NULL) String newLocation,
        @JsonInclude(JsonInclude.Include.NON_NULL) String oldExactLocation,
        @JsonInclude(JsonInclude.Include.NON_NULL) String newExactLocation) {

    /**
     * Construct a new change without locations.
     */
    public Change(String oid, ChangeType changeType, ValueType valueType, String interlisName, String attributePath, Value oldValue, Value newValue) {
        this(oid, changeType, valueType, interlisName, attributePath, oldValue, newValue, null, null, null, null);
    }

    /**
     * Construct a new change for an attribute from an attributePath, old and new value.
     */
    public static Change attribute(String attributePath, Value oldValue, Value newValue) {
        var changeType = oldValue == null ? ChangeType.ADDED : newValue == null ? ChangeType.DELETED : ChangeType.CHANGED;
        var valueType = oldValue == null ? newValue.getValueType() : oldValue.getValueType();

        return new Change(null, changeType, valueType, null, attributePath, oldValue, newValue);
    }

    /**
     * Construct a new change for an object that only the second state has, located by the object.
     */
    public static Change added(ObjectValue object) {
        return new Change(object.getOid(), ChangeType.ADDED, ValueType.OBJECT, object.getTag(), null, null, null).withLocations(null, object.getLocation());
    }

    /**
     * Construct a new change for an object that only the first state has, located by the object.
     */
    public static Change deleted(ObjectValue object) {
        return new Change(object.getOid(), ChangeType.DELETED, ValueType.OBJECT, object.getTag(), null, null, null).withLocations(object.getLocation(), null);
    }

    /**
     * Get a new Change where the oid and tag properties are set according to the object.
     */
    public Change withObject(ObjectValue object) {
        return new Change(object.getOid(), changeType, valueType, object.getTag(), attributePath, oldValue, newValue, oldLocation, newLocation, oldExactLocation, newExactLocation);
    }

    /**
     * Get a new Change where the attribute path is prefixed with the given base attribute name.
     */
    public Change withBaseAttribute(String attributeName) {
        var combinedPath = attributePath.isEmpty() ? attributeName : attributeName + "." + attributePath;
        return new Change(oid, changeType, valueType, interlisName, combinedPath, oldValue, newValue, oldLocation, newLocation, oldExactLocation, newExactLocation);
    }

    /**
     * Get a new Change with the given locations in the old and the new state, {@code null} for none.
     */
    public Change withLocations(Location oldLocation, Location newLocation) {
        return new Change(oid, changeType, valueType, interlisName, attributePath, oldValue, newValue,
                oldLocation == null ? null : oldLocation.approximated(),
                newLocation == null ? null : newLocation.approximated(),
                oldLocation == null ? null : oldLocation.exact(),
                newLocation == null ? null : newLocation.exact());
    }
}
