package io.github.sob1234509876.osc.client;

import io.github.sob1234509876.osc.api.resource.OscApiMessageType;
import io.github.sob1234509876.osc.client.component.OscLibraryPropertyComponent;
import io.github.sob1234509876.osc.client.exception.OscClientError;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.nio.charset.StandardCharsets;
import java.time.Instant;

import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

/**
 * REST template checks against a stubbed {@link RestClient} (MockRestServiceServer): JSON
 * deserialization, cursor parameters, long[] returns, the description-header error contract
 * and multipart upload -- no network involved.
 */
class OscTemplateTest {

    private MockRestServiceServer server;
    private OscTemplate template;

    @BeforeEach
    void setUp() {
        // Same wiring as OscClientConfiguration: baseUrl from the property, mock transport on top.
        var builder = RestClient.builder().baseUrl(new OscLibraryPropertyComponent().getBaseUri());
        server = MockRestServiceServer.bindTo(builder).build();
        template = new OscTemplate(builder.build(), new OscLibraryPropertyComponent());
    }

    @Test
    void getChatUserParsesJsonAndSendsQueryParam() {
        server.expect(requestTo("http://localhost:8081/public/chat-user?id=7"))
                .andRespond(withSuccess("{\"id\":7,\"bio\":\"hello\"}", MediaType.APPLICATION_JSON));

        var user = template.getChatUser(7);

        assertEquals(7, user.getId());
        assertEquals("hello", user.getBio());
        server.verify();
    }

    @Test
    void getMessagesSendsCursorParamsAndParsesMessageList() {
        server.expect(requestTo("http://localhost:8081/public/message?chatId=3&before=100&limit=10"))
                .andRespond(withSuccess("""
                        [{"id":99,"chatId":3,"roomId":null,"senderId":2,"type":"TEXT","content":"hi","fileId":null,"createTime":"2024-01-01T00:00:00Z"}]
                        """, MediaType.APPLICATION_JSON));

        var messages = template.getMessages(3L, null, 100L, 10L);

        assertEquals(1, messages.size());
        assertEquals(99, messages.get(0).getId());
        assertEquals(OscApiMessageType.TEXT, messages.get(0).getType());
        assertEquals("hi", messages.get(0).getContent());
        assertEquals(Instant.parse("2024-01-01T00:00:00Z"), messages.get(0).getCreateTime());
        server.verify();
    }

    @Test
    void getFriendsAttachesBearerJwtAndParsesLongArray() {
        server.expect(requestTo("http://localhost:8081/private/friends"))
                .andExpect(header("Authorization", "Bearer osa-token"))
                .andRespond(withSuccess("[11,2147483648]", MediaType.APPLICATION_JSON));

        template.setJwt("osa-token");
        var friends = template.getFriends();

        assertArrayEquals(new long[]{11, 2147483648L}, friends);
        server.verify();
    }

    @Test
    void errorStatusThrowsOscClientErrorWithDescriptionHeader() {
        var headers = new HttpHeaders();
        headers.set(OscTemplate.DESCRIPTION_HEADER, "Room not found");

        server.expect(requestTo("http://localhost:8081/public/room?id=5"))
                .andRespond(withStatus(HttpStatus.NOT_FOUND).headers(headers));

        var error = assertThrows(OscClientError.class, () -> template.getRoom(5));

        assertEquals(404, error.getStatus());
        assertEquals("Room not found", error.getDescription());
        server.verify();
    }

    @Test
    void errorWithoutDescriptionFallsBackToSpringErrorJsonBody() {
        server.expect(requestTo("http://localhost:8081/public/chat?id=9"))
                .andRespond(withStatus(HttpStatus.FORBIDDEN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .body("{\"timestamp\":\"2024-01-01T00:00:00.000+00:00\",\"status\":403,\"error\":\"Forbidden\",\"path\":\"/public/chat\"}"));

        var error = assertThrows(OscClientError.class, () -> template.getChat(9));

        assertEquals(403, error.getStatus());
        assertEquals("Forbidden", error.getDescription());
        server.verify();
    }

    @Test
    void uploadMessagePostsUrlencodedFormAndParsesMessage() {
        server.expect(requestTo("http://localhost:8081/private/upload-message"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("Authorization", "Bearer osa-token"))
                .andExpect(content().string(allOf(
                        containsString("roomId=5"),
                        containsString("type=TEXT"),
                        containsString("content=hello"))))
                .andRespond(withSuccess("""
                        {"id":9,"chatId":null,"roomId":5,"senderId":2,"type":"TEXT","content":"hello","fileId":null,"createTime":"2024-01-01T00:00:00Z"}
                        """, MediaType.APPLICATION_JSON));

        template.setJwt("osa-token");
        var message = template.uploadMessage(null, null, 5L, "TEXT", "hello", null);

        assertEquals(9, message.getId());
        assertEquals(OscApiMessageType.TEXT, message.getType());
        assertEquals("hello", message.getContent());
        server.verify();
    }

    @Test
    void uploadFileSendsMultipartAndParsesFileResource() {
        server.expect(requestTo("http://localhost:8081/private/upload-file"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("Content-Type", containsString("multipart/form-data")))
                .andExpect(content().string(allOf(
                        containsString("name=\"file\""),
                        containsString("filename=\"hello.txt\""),
                        containsString("text/plain"),
                        containsString("hello"))))
                .andRespond(withSuccess("""
                        {"id":42,"uploaderId":2,"name":"hello.txt","size":5,"contentType":"text/plain","ftpPath":"osc-file/42","createTime":"2024-01-01T00:00:00Z"}
                        """, MediaType.APPLICATION_JSON));

        template.setJwt("osa-token");
        var file = template.uploadFile("hello.txt", "text/plain", "hello".getBytes(StandardCharsets.UTF_8));

        assertEquals(42, file.getId());
        assertEquals("hello.txt", file.getName());
        assertEquals("text/plain", file.getContentType());
        assertEquals(5, file.getSize());
        server.verify();
    }

    @Test
    void pathPrefixIsPrependedAndDeleteChatCarriesQueryParams() {
        var builder = RestClient.builder().baseUrl(new OscLibraryPropertyComponent().getBaseUri());
        var prefixedServer = MockRestServiceServer.bindTo(builder).build();
        var config = new OscLibraryPropertyComponent();
        config.setPathPrefix("/osc-api");
        var prefixed = new OscTemplate(builder.build(), config);

        prefixedServer.expect(requestTo("http://localhost:8081/osc-api/private/chat/delete-chat?chatId=8"))
                .andExpect(method(HttpMethod.DELETE))
                .andExpect(header("Authorization", "Bearer osa-token"))
                .andRespond(withSuccess("{\"id\":8,\"userAId\":1,\"userBId\":2,\"createTime\":\"2024-01-01T00:00:00Z\"}", MediaType.APPLICATION_JSON));

        prefixed.setJwt("osa-token");
        var chat = prefixed.deleteChat(8);

        assertEquals(8, chat.getId());
        assertEquals(2, chat.getUserBId());
        prefixedServer.verify();
    }

}
