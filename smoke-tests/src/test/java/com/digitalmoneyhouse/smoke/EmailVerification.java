package com.digitalmoneyhouse.smoke;

import io.restassured.http.ContentType;
import io.restassured.response.Response;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.notNullValue;

final class EmailVerification {

    private EmailVerification() {
    }

    static void confirm(String email, Response registration) {
        String code = registration.header("X-Verification-Code");
        given()
                .contentType(ContentType.JSON)
                .body("""
                        {"email":"%s","code":"%s"}
                        """.formatted(email, code))
                .when()
                .post("/auth/verify-email")
                .then()
                .statusCode(200)
                .body("message", notNullValue());
    }
}
