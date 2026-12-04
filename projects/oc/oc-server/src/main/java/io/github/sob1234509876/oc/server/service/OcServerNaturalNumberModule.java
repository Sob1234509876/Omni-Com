package io.github.sob1234509876.oc.server.service;

import com.fasterxml.jackson.core.JsonGenerator;
import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.databind.DeserializationContext;
import com.fasterxml.jackson.databind.SerializerProvider;
import com.fasterxml.jackson.databind.deser.std.StdDeserializer;
import com.fasterxml.jackson.databind.ser.std.StdSerializer;
import com.fasterxml.jackson.databind.module.SimpleModule;
import io.github.sob1234509876.oc.googology.Natural;
import io.github.sob1234509876.oc.googology.NaturalNumber;
import lombok.NonNull;

import java.io.IOException;

/**
 * The Jackson module for the engine's {@link NaturalNumber} quantity type: serialized as the
 * {@link NaturalNumber#toString() Natural spelling} the whole oc contract carries (health,
 * shield, amounts — every value may exceed {@code long}), deserialized through
 * {@link Natural#parse(String)} so the full grammar (digits, scientific shorthand, hyperoperation
 * towers, {@code BEYOND}) reads back. An integral JSON number is accepted too — amounts are
 * natural numbers, so a bare {@code 42} is unambiguous.
 *
 * <p>Registered on both faces: the {@link NaturalNumber} interface (the declared type of API
 * fields) and the concrete {@link Natural} (the engine's only implementation — Jackson looks
 * serializers up by runtime class, so a Natural-typed value needs its own registration to reach
 * the string form instead of a bean decomposition).
 */
public class OcServerNaturalNumberModule extends SimpleModule {

    /** Single shared instance; the module is stateless. */
    public static final OcServerNaturalNumberModule INSTANCE = new OcServerNaturalNumberModule();

    public OcServerNaturalNumberModule() {
        super("oc-server-natural-number");
        addSerializer(NaturalNumber.class, new NaturalNumberSerializer());
        addSerializer(Natural.class, new NaturalNumberSerializer());
        addDeserializer(NaturalNumber.class, new NaturalNumberDeserializer());
        addDeserializer(Natural.class, new NaturalDeserializer());
    }

    /** Writes the Natural spelling ({@code "42"}, {@code "10^100"}, {@code "BEYOND"}). */
    public static class NaturalNumberSerializer extends StdSerializer<@NonNull NaturalNumber> {

        public NaturalNumberSerializer() {
            super(NaturalNumber.class);
        }

        @Override
        public void serialize(@NonNull NaturalNumber value, @NonNull JsonGenerator generator,
                @NonNull SerializerProvider provider) throws IOException {
            generator.writeString(value.toString());
        }

    }

    /** Reads the Natural spelling back, or a bare integral number token. */
    public static class NaturalNumberDeserializer extends StdDeserializer<@NonNull NaturalNumber> {

        public NaturalNumberDeserializer() {
            super(NaturalNumber.class);
        }

        @Override
        public @NonNull NaturalNumber deserialize(@NonNull JsonParser parser,
                @NonNull DeserializationContext context) throws IOException {
            if (parser.currentToken().isNumeric()) {
                return Natural.of(parser.getLongValue());
            }
            var text = parser.getValueAsString();
            var parsed = Natural.parse(text);
            if (parsed.isEmpty()) {
                throw context.weirdStringException(text, NaturalNumber.class,
                        "not a natural number spelling");
            }
            return parsed.get();
        }

    }

    /**
     * The concrete {@link Natural} face of the same codec; the shared deserializer always produces
     * a {@link Natural} ({@code parse} and {@code of} do), so the cast is the contract.
     */
    public static class NaturalDeserializer extends StdDeserializer<@NonNull Natural> {

        public NaturalDeserializer() {
            super(Natural.class);
        }

        @Override
        public @NonNull Natural deserialize(@NonNull JsonParser parser,
                @NonNull DeserializationContext context) throws IOException {
            return (Natural) new NaturalNumberDeserializer().deserialize(parser, context);
        }

    }

}
