package com.beyt.jdq.jpa.resolver.expression;

import com.beyt.jdq.jpa.BaseTestInstance;
import com.beyt.jdq.jpa.TestApplication;
import com.beyt.jdq.jpa.testenv.entity.school.Course;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.annotation.DirtiesContext;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The expression style through a real HTTP server. The URLs are sent exactly as written here, so this covers what
 * the URL layer does to an expression: which characters arrive untouched and what percent encoding and '+' become.
 */
@SpringBootTest(classes = {TestApplication.class, ExpressionStyleTestConfig.class}, webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class ExpressionStyleHttpTest extends BaseTestInstance {

    private static final String SPECIAL = "Çağrı; (x, y): 'q' or a;b";

    /**
     * Its standard Base64 form (YT5iP2N+fg==) contains '+' and ends with padding.
     */
    private static final String PLUS = "a>b?c~~";

    private final HttpClient client = HttpClient.newHttpClient();

    @Value("${local.server.port}")
    private int port;

    @BeforeAll
    void addCoursesWithSpecialCharacters() {
        courseRepository.saveAllAndFlush(List.of(Course.of(SPECIAL, "special"), Course.of(PLUS, "plus")));
    }

    @Test
    void expressionCharactersNeedNoEncoding() throws Exception {
        assertEquals(List.of("Calculus I", "Calculus II", "Physics I", "Physics II"),
                names("/test-api/course?where=name:starts:Physics;or;name:starts:Calculus"));
        assertEquals(List.of("Calculus II", "Physics I", "Physics II"),
                names("/test-api/course?where=maxStudentCount:gt:60;(name:contains:Calculus;or;name:contains:Physics)"));
        assertEquals(List.of("Introduction to Computer Science", "Calculus I", "Biology I", "Biology II", "English Literature I"),
                names("/test-api/course?where=active:!null"));
        assertEquals(List.of("Calculus I", "Physics I"),
                names("/test-api/course?where=name:eq:Calculus%20I,Physics%20I"));
    }

    @Test
    void sortPageAndSizeInOneUrl() throws Exception {
        assertEquals(List.of("Calculus II", "Physics I", "Physics II", "Calculus I"),
                names("/test-api/course/as-page?where=maxStudentCount:ge:50&sort=-maxStudentCount,name&page=0&size=4"));
    }

    /**
     * A browser sends the left join sign as %3C.
     */
    @Test
    void percentEncodedJoinSignAndText() throws Exception {
        assertEquals(List.of("Introduction to Computer Science", "Calculus I"),
                names("/test-api/course?where=students%3Cname:eq:John%20Doe"));
        assertEquals(List.of(SPECIAL),
                names("/test-api/course?where=name:starts:%C3%87a%C4%9Fr%C4%B1"));
    }

    @Test
    void base64InTheUrl() throws Exception {
        assertEquals(List.of(SPECIAL), names("/test-api/course?where=name:eq::" + Base64.getUrlEncoder().withoutPadding().encodeToString(SPECIAL.getBytes(StandardCharsets.UTF_8))));
        assertEquals(List.of(SPECIAL), names("/test-api/course?where=(name:contains::" + Base64.getUrlEncoder().withoutPadding().encodeToString("; (x, y)".getBytes(StandardCharsets.UTF_8)) + ");active:null"));
    }

    /**
     * Standard Base64 written into the URL as it is: the '+' reaches the server as a space and is still understood.
     */
    @Test
    void standardBase64WithPlusAndPadding() throws Exception {
        String standard = Base64.getEncoder().encodeToString(PLUS.getBytes(StandardCharsets.UTF_8));
        assertTrue(standard.contains("+") && standard.endsWith("="), standard);

        assertEquals(List.of(PLUS), names("/test-api/course?where=name:eq::" + standard));
    }

    @Test
    void invalidRequestsAreAnsweredWith400() throws Exception {
        assertEquals(400, send("/test-api/course?where=name:like:Calculus").statusCode());
        assertEquals(400, send("/test-api/course?where=name:eq:Calculus;").statusCode());
        assertEquals(400, send("/test-api/course?where=name:eq::Calculus%20I").statusCode());
        assertEquals(400, send("/test-api/course/as-page?size=ten").statusCode());
        assertEquals(400, send("/test-api/course?key0=name&operation0=CONTAIN&values0=Calculus").statusCode());
    }

    private List<String> names(String pathAndQuery) throws Exception {
        HttpResponse<String> response = send(pathAndQuery);
        assertEquals(200, response.statusCode(), response.body());

        List<String> names = new ArrayList<>();
        Matcher matcher = Pattern.compile("\"name\":\"((?:[^\"\\\\]|\\\\.)*)\"").matcher(response.body());
        while (matcher.find()) {
            names.add(matcher.group(1));
        }
        return names;
    }

    private HttpResponse<String> send(String pathAndQuery) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + pathAndQuery)).GET().build();
        return client.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
    }
}
