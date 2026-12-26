package jp.nestaida.gsiworld.world;

import java.io.DataOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.util.List;

final class NbtWriter {
    @FunctionalInterface interface Payload { void write(DataOutputStream out) throws IOException; }

    private NbtWriter() { }

    static void rootCompound(OutputStream output, Payload body) throws IOException {
        var out = new DataOutputStream(output);
        out.writeByte(10);
        out.writeUTF("");
        body.write(out);
        out.writeByte(0);
        out.flush();
    }

    static void byteTag(DataOutputStream out, String name, int value) throws IOException {
        named(out, 1, name, data -> data.writeByte(value));
    }
    static void shortTag(DataOutputStream out, String name, int value) throws IOException {
        named(out, 2, name, data -> data.writeShort(value));
    }
    static void intTag(DataOutputStream out, String name, int value) throws IOException {
        named(out, 3, name, data -> data.writeInt(value));
    }
    static void longTag(DataOutputStream out, String name, long value) throws IOException {
        named(out, 4, name, data -> data.writeLong(value));
    }
    static void floatTag(DataOutputStream out, String name, float value) throws IOException {
        named(out, 5, name, data -> data.writeFloat(value));
    }
    static void stringTag(DataOutputStream out, String name, String value) throws IOException {
        named(out, 8, name, data -> data.writeUTF(value));
    }
    static void byteArrayTag(DataOutputStream out, String name, byte[] value) throws IOException {
        named(out, 7, name, data -> { data.writeInt(value.length); data.write(value); });
    }
    static void longArrayTag(DataOutputStream out, String name, long[] value) throws IOException {
        named(out, 12, name, data -> { data.writeInt(value.length); for (long v : value) data.writeLong(v); });
    }
    static void compoundTag(DataOutputStream out, String name, Payload body) throws IOException {
        named(out, 10, name, data -> { body.write(data); data.writeByte(0); });
    }
    static void compoundPayload(DataOutputStream out, Payload body) throws IOException {
        body.write(out);
        out.writeByte(0);
    }
    static void listTag(DataOutputStream out, String name, int elementType, List<Payload> values) throws IOException {
        named(out, 9, name, data -> {
            data.writeByte(elementType);
            data.writeInt(values.size());
            for (Payload value : values) value.write(data);
        });
    }
    static void stringList(DataOutputStream out, String name, List<String> values) throws IOException {
        named(out, 9, name, data -> {
            data.writeByte(8);
            data.writeInt(values.size());
            for (String value : values) data.writeUTF(value);
        });
    }
    static void named(DataOutputStream out, int type, String name, Payload payload) throws IOException {
        out.writeByte(type);
        out.writeUTF(name);
        payload.write(out);
    }
}
