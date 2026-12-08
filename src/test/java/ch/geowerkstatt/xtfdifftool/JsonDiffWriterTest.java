package ch.geowerkstatt.xtfdifftool;

import ch.geowerkstatt.xtfdifftool.diff.Change;
import ch.geowerkstatt.xtfdifftool.diff.ChangeType;
import ch.geowerkstatt.xtfdifftool.diff.ValueType;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertEquals;

public final class JsonDiffWriterTest {
    @Test
    public void writeNoChanges() throws IOException {
        String json = serializeChanges();
        assertEquals("[]", json);
    }

    @Test
    public void writeSingleAddedObject() throws IOException {
        Change change = new Change("o1", ChangeType.ADDED, ValueType.OBJECT, "ClassName", null, null, null);
        String json = serializeChanges(change);
        assertEquals("""
                [{"oid":"o1","changeType":"added","valueType":"object","interlisName":"ClassName","attributePath":null,"oldValue":null,"newValue":null}]""", json);
    }

    @Test
    public void writeAddedAndDeletedObjects() throws IOException {
        String json = serializeChanges(
                new Change("o1", ChangeType.ADDED, ValueType.OBJECT, "ClassName", null, null, null),
                new Change("o2", ChangeType.DELETED, ValueType.OBJECT, "ClassName", null, null, null)
        );
        assertEquals("""
                [{"oid":"o1","changeType":"added","valueType":"object","interlisName":"ClassName","attributePath":null,"oldValue":null,"newValue":null},{"oid":"o2","changeType":"deleted","valueType":"object","interlisName":"ClassName","attributePath":null,"oldValue":null,"newValue":null}]""", json);
    }

    @Test
    public void writeChangeWithLocations() throws IOException {
        Change change = new Change("o1", ChangeType.CHANGED, ValueType.ATTRIBUTE, "ClassName", "text", null, null, "POINT (1 2)", "POINT (1 3)", null, null);
        String json = serializeChanges(change);
        assertEquals("""
                [{"oid":"o1","changeType":"changed","valueType":"attribute","interlisName":"ClassName","attributePath":"text","oldValue":null,"newValue":null,"oldLocation":"POINT (1 2)","newLocation":"POINT (1 3)"}]""", json);
    }

    @Test
    public void writeAddedObjectWithoutOldLocation() throws IOException {
        Change change = new Change("o1", ChangeType.ADDED, ValueType.OBJECT, "ClassName", null, null, null, null, "POINT (1 2)", null, null);
        String json = serializeChanges(change);
        assertEquals("""
                [{"oid":"o1","changeType":"added","valueType":"object","interlisName":"ClassName","attributePath":null,"oldValue":null,"newValue":null,"newLocation":"POINT (1 2)"}]""", json);
    }

    @Test
    public void writeChangeWithExactLocations() throws IOException {
        Change change = new Change("o1", ChangeType.CHANGED, ValueType.ATTRIBUTE, "ClassName", "text", null, null, "POINT (1 2)", "POINT (1 3)",
                "0101000000000000000000F03F0000000000000040", "0101000000000000000000F03F0000000000000840");
        String json = serializeChanges(change);
        assertEquals("""
                [{"oid":"o1","changeType":"changed","valueType":"attribute","interlisName":"ClassName","attributePath":"text","oldValue":null,"newValue":null,"oldLocation":"POINT (1 2)","newLocation":"POINT (1 3)",\
                "oldExactLocation":"0101000000000000000000F03F0000000000000040","newExactLocation":"0101000000000000000000F03F0000000000000840"}]""", json);
    }

    private String serializeChanges(Change... changes) throws IOException {
        ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
        try (JsonDiffWriter writer = new JsonDiffWriter(outputStream)) {
            for (Change change : changes) {
                writer.writeChange(change);
            }
        }
        return outputStream.toString(StandardCharsets.UTF_8);
    }
}
