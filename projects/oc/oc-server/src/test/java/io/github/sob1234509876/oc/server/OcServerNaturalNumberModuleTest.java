package io.github.sob1234509876.oc.server;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.github.sob1234509876.oc.googology.Natural;
import io.github.sob1234509876.oc.googology.NaturalNumber;
import io.github.sob1234509876.oc.server.service.OcServerNaturalNumberModule;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.IOException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * The NaturalNumber Jackson module: values ride the Natural spelling both ways, a bare integral
 * number reads back, unknown spellings fail loudly, and both registration faces (the
 * {@link NaturalNumber} interface and the concrete {@link Natural}) use the same codec.
 */
class OcServerNaturalNumberModuleTest {

    private final ObjectMapper mapper = new ObjectMapper()
            .registerModule(OcServerNaturalNumberModule.INSTANCE);

    @Test
    @DisplayName("序列化走 Natural 拼写（精确数字与 BEYOND）")
    void serializesToNaturalSpelling() throws IOException {
        assertEquals("\"42\"", mapper.writeValueAsString(Natural.of(42L)));
        assertEquals("\"0\"", mapper.writeValueAsString(Natural.ZERO));
        // The scientific shorthand parses to the exact value, which then prints as plain digits.
        assertEquals("\"1000\"", mapper.writeValueAsString(Natural.parse("1e3").orElseThrow()));
        assertEquals("\"BEYOND\"", mapper.writeValueAsString(Natural.BEYOND));
    }

    @Test
    @DisplayName("接口面反序列化：拼写回读、裸数字回读")
    void readsNaturalNumberFace() throws IOException {
        assertEquals(Natural.of(42L), mapper.readValue("\"42\"", NaturalNumber.class));
        assertEquals(Natural.BEYOND, mapper.readValue("\"BEYOND\"", NaturalNumber.class));
        assertEquals(Natural.of(1000L), mapper.readValue("\"1e3\"", NaturalNumber.class));
        assertEquals(Natural.of(7L), mapper.readValue("7", NaturalNumber.class));
    }

    @Test
    @DisplayName("具体类面同款：Natural 声明类型的字段同走字符串编解码")
    void readsAndWritesConcreteNaturalFace() throws IOException {
        assertEquals(Natural.of(42L), mapper.readValue("\"42\"", Natural.class));
        assertEquals("\"42\"", mapper.writeValueAsString((Object) Natural.of(42L)));
    }

    @Test
    @DisplayName("非法拼写直接报错，绝不静默回退")
    void rejectsGarbageSpelling() {
        assertThrows(IOException.class, () -> mapper.readValue("\"not a number\"", NaturalNumber.class));
        assertThrows(IOException.class, () -> mapper.readValue("\"-1\"", NaturalNumber.class));
    }

}
