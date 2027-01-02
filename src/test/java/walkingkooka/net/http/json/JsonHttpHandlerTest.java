/*
 * Copyright 2020 Miroslav Pokorny (github.com/mP1)
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 *
 */

package walkingkooka.net.http.json;

import org.junit.jupiter.api.Test;
import walkingkooka.Cast;
import walkingkooka.ToStringTesting;
import walkingkooka.net.Url;
import walkingkooka.net.header.AcceptCharset;
import walkingkooka.net.header.CharsetName;
import walkingkooka.net.header.ETag;
import walkingkooka.net.header.HttpHeaderName;
import walkingkooka.net.header.MediaType;
import walkingkooka.net.http.HttpEntity;
import walkingkooka.net.http.HttpMethod;
import walkingkooka.net.http.HttpProtocolVersion;
import walkingkooka.net.http.HttpStatusCode;
import walkingkooka.net.http.HttpTransport;
import walkingkooka.net.http.server.FakeHttpHandlerContext;
import walkingkooka.net.http.server.HttpHandlerTesting2;
import walkingkooka.net.http.server.HttpRequest;
import walkingkooka.net.http.server.HttpRequests;
import walkingkooka.net.http.server.HttpResponse;
import walkingkooka.net.http.server.HttpResponseHttpServerException;
import walkingkooka.net.http.server.HttpResponses;
import walkingkooka.text.HasLineEndingTesting;
import walkingkooka.tree.json.JsonNode;
import walkingkooka.tree.json.JsonPropertyName;

import java.util.Optional;
import java.util.function.BiFunction;

import static org.junit.jupiter.api.Assertions.assertThrows;

public final class JsonHttpHandlerTest implements HttpHandlerTesting2<JsonHttpHandler<FakeHttpHandlerContext>, FakeHttpHandlerContext>,
    HasLineEndingTesting,
    ToStringTesting {

    private final static JsonNode INPUT = JsonNode.object()
        .set(
            JsonPropertyName.with("input"),
            123.5
        );

    private final static JsonNode OUTPUT = JsonNode.object()
        .set(
            JsonPropertyName.with("output"),
            45.75
        );

    private final BiFunction<JsonNode, FakeHttpHandlerContext, JsonNode> HANDLER = (JsonNode in, FakeHttpHandlerContext context) -> {
        this.checkEquals(INPUT, in);
        return OUTPUT;
    };

    private final static HttpHeaderName<ETag> POST_HEADER_NAME = HttpHeaderName.E_TAG;
    private final static ETag POST_HEADER_VALUE = ETag.wildcard();

    private final static BiFunction<HttpEntity, FakeHttpHandlerContext, HttpEntity> POST = (final HttpEntity httpEntity, final FakeHttpHandlerContext context) ->
        httpEntity.addHeader(
            POST_HEADER_NAME,
            POST_HEADER_VALUE
        );

    private static final HttpProtocolVersion HTTP_PROTOCOL_VERSION = HttpProtocolVersion.VERSION_1_0;

    @Test
    public void testWithNullHandlerFails() {
        assertThrows(
            NullPointerException.class,
            () -> JsonHttpHandler.with(
                null,
                POST,
                LINE_ENDING
            )
        );
    }

    @Test
    public void testWithNullPostFails() {
        assertThrows(
            NullPointerException.class,
            () -> JsonHttpHandler.with(
                HANDLER,
                null,
                LINE_ENDING
            )
        );
    }

    @Test
    public void testWithNullLineEndingFails() {
        assertThrows(
            NullPointerException.class,
            () -> JsonHttpHandler.with(
                HANDLER,
                POST,
                null
            )
        );
    }

    // handle...........................................................................................................

    @Test
    public void testHandleMissingRequestBodyFails() {
        final HttpResponse expected = HttpResponses.recording();

        expected.setVersion(HTTP_PROTOCOL_VERSION);
        expected.setStatus(HttpStatusCode.BAD_REQUEST.setMessage("Required body missing"));
        expected.setEntity(HttpEntity.EMPTY);

        this.handleAndCheck(
            this.request(HttpEntity.EMPTY
                .setBodyText("")
                .setContentLength()),
            expected
        );
    }

    @Test
    public void testHandleInvalidContentLengthFails() {
        final HttpResponse expected = HttpResponses.recording();

        expected.setVersion(HTTP_PROTOCOL_VERSION);
        expected.setStatus(HttpStatusCode.BAD_REQUEST.setMessage("Content-Length: 100 != body length=2 mismatch"));
        expected.setEntity(HttpEntity.EMPTY);

        this.handleAndCheck(
            this.request(HttpEntity.EMPTY
                .setContentType(MediaType.APPLICATION_JSON)
                .addHeader(HttpHeaderName.CONTENT_LENGTH, 100L)
                .setBodyText("{}")),
            expected
        );
    }

    @Test
    public void testHandleInvalidRequestBodyFails() {
        final HttpResponse expected = HttpResponses.recording();

        expected.setVersion(HTTP_PROTOCOL_VERSION);
        expected.setStatus(HttpStatusCode.BAD_REQUEST.setMessage("End of text, expected [OBJECT_PROPERTY, {[WHITESPACE], \",\", OBJECT_PROPERTY_REQUIRED}], [WHITESPACE], \"}\""));
        expected.setEntity(HttpEntity.EMPTY);

        this.handleAndCheck(
            this.request(
                HttpEntity.EMPTY
                    .setBodyText("{")
                    .setContentLength()
            ),
            expected
        );
    }

    @Test
    public void testHandleContentLengthMissingFails() {
        final HttpResponse expected = HttpResponses.recording();

        expected.setVersion(HTTP_PROTOCOL_VERSION);
        expected.setStatus(HttpStatusCode.LENGTH_REQUIRED.status());
        expected.setEntity(HttpEntity.EMPTY);

        this.handleAndCheck(
            this.request(
                HttpEntity.EMPTY
                    .setBodyText("{")
            ),
            expected
        );
    }

    @Test
    public void testHandleSuccessMissingAcceptCharset() {
        final HttpResponse expected = HttpResponses.recording();

        expected.setVersion(HTTP_PROTOCOL_VERSION);
        expected.setStatus(HttpStatusCode.OK.status());
        expected.setEntity(
            HttpEntity.EMPTY
                .setContentType(MediaType.APPLICATION_JSON.setCharset(CharsetName.UTF_8))
                .addHeader(POST_HEADER_NAME, POST_HEADER_VALUE)
                .setBodyText(OUTPUT.toString())
                .setContentLength()
        );

        this.handleAndCheck(
            this.request(
                HttpEntity.EMPTY
                    .setBodyText(INPUT.toString())
                    .setContentLength()
            ),
            expected
        );
    }

    @Test
    public void testHandleSuccess() {
        final CharsetName charsetName = CharsetName.UTF_16;

        final HttpResponse expected = HttpResponses.recording();

        expected.setVersion(HTTP_PROTOCOL_VERSION);
        expected.setStatus(HttpStatusCode.OK.status());
        expected.setEntity(
            HttpEntity.EMPTY
                .setContentType(MediaType.APPLICATION_JSON.setCharset(charsetName))
                .addHeader(POST_HEADER_NAME, POST_HEADER_VALUE)
                .setBodyText(OUTPUT.toString())
                .setContentLength()
        );

        this.handleAndCheck(
            this.request(
                HttpEntity.EMPTY
                    .addHeader(
                        HttpHeaderName.ACCEPT_CHARSET,
                        AcceptCharset.parse(
                            charsetName.text()
                        )
                    ).setBodyText(INPUT.toString())
                    .setContentLength()
            ),
            expected
        );
    }

    @Test
    public void testHandleNotFound() {
        this.handleExceptionAndCheck(
            new HttpResponseHttpServerException(
                HttpStatusCode.NOT_FOUND.status(),
                HttpResponseHttpServerException.NO_ENTITY
            )
        );
    }

    @Test
    public void testHandleExceptionWithEntity() {
        this.handleExceptionAndCheck(
            new HttpResponseHttpServerException(
                HttpStatusCode.CONFLICT.setMessage("Already exists"),
                Optional.of(
                    HttpEntity.EMPTY
                        .setBodyText("Duplicate")
                        .setContentLength()
                )
            )
        );
    }

    private void handleExceptionAndCheck(final HttpResponseHttpServerException exception) {
        final HttpResponse expected = HttpResponses.recording();

        expected.setVersion(HTTP_PROTOCOL_VERSION);
        expected.setStatus(exception.status());
        expected.setEntity(exception.entity().orElse(HttpEntity.EMPTY));

        this.handleAndCheck(
            JsonHttpHandler.with(
                (final JsonNode input, final FakeHttpHandlerContext context) -> {
                    throw exception;
                },
                POST,
                LINE_ENDING
            ),
            this.request(
                HttpEntity.EMPTY
                    .setBodyText(INPUT.toString())
                    .setContentLength()
            ),
            new FakeHttpHandlerContext(),
            expected
        );
    }

    @Test
    public void testHandleSuccessNoContent() {
        final CharsetName charsetName = CharsetName.UTF_16;

        final HttpResponse expected = HttpResponses.recording();

        expected.setVersion(HTTP_PROTOCOL_VERSION);
        expected.setStatus(HttpStatusCode.NO_CONTENT.status());
        expected.setEntity(
            HttpEntity.EMPTY
                .addHeader(POST_HEADER_NAME, POST_HEADER_VALUE)
        );

        this.handleAndCheck(
            JsonHttpHandler.with(
                (JsonNode inputIgnored, final FakeHttpHandlerContext context) -> null,
                POST,
                LINE_ENDING
            ),
            this.request(
                HttpEntity.EMPTY
                    .addHeader(
                        HttpHeaderName.ACCEPT_CHARSET,
                        AcceptCharset.parse(
                            charsetName.text()
                        )
                    ).setBodyText(INPUT.toString())
                    .setContentLength()
            ),
            new FakeHttpHandlerContext(),
            expected
        );
    }

    @Override
    public JsonHttpHandler<FakeHttpHandlerContext> createHttpHandler() {
        return JsonHttpHandler.with(
            HANDLER,
            POST,
            LINE_ENDING
        );
    }

    private HttpRequest request(final HttpEntity entity) {
        return this.request(HttpMethod.POST, entity);
    }

    private HttpRequest request(final HttpMethod method,
                                final HttpEntity entity) {
        this.checkNotEquals(null, method, "method");
        this.checkNotEquals(null, entity, "entity");

        return HttpRequests.value(
            HttpTransport.UNSECURED,
            method,
            Url.parseRelative("/handler"),
            HTTP_PROTOCOL_VERSION,
            entity
        );
    }

    @Override
    public FakeHttpHandlerContext createContext() {
        return new FakeHttpHandlerContext();
    }

    // toString.........................................................................................................

    @Test
    public void testToString() {
        this.toStringAndCheck(
            JsonHttpHandler.with(
                HANDLER,
                POST,
                LINE_ENDING
            ),
            HANDLER + " " + POST
        );
    }

    // ClassTesting.....................................................................................................

    @Override
    public Class<JsonHttpHandler<FakeHttpHandlerContext>> type() {
        return Cast.to(JsonHttpHandler.class);
    }
}
