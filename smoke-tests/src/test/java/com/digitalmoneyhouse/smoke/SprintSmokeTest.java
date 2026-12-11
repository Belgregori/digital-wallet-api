package com.digitalmoneyhouse.smoke;

import io.restassured.RestAssured;
import io.restassured.http.ContentType;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.anyOf;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.matchesPattern;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.notNullValue;

@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class SprintSmokeTest {

    private static String email;
    private static String alias;
    private static String cardNumber;
    private static int userId;
    private static int accountId;
    private static String token;
    private static int cardId;

    @BeforeAll
    static void pointAtTheGateway() {
        RestAssured.baseURI = "http://localhost:8080";
        String suffix = Long.toHexString(System.nanoTime()).replaceAll("[0-9]", "x");
        email = "smoke" + System.nanoTime() + "@example.com";
        alias = suffix.substring(0, 3) + "." + suffix.substring(3, 6) + "." + suffix.substring(6, 9);
        cardNumber = String.format("%016d", Math.floorMod(System.nanoTime(), 10_000_000_000_000_000L));
    }

    @Test
    @Order(1)
    void registerCreatesTheUserAndTheAccount() {
        String dni = String.format("%08d", Math.floorMod(System.nanoTime(), 100_000_000L));
        var registeredResponse = given()
                .contentType(ContentType.JSON)
                .body("""
                        {
                          "firstName": "Ana",
                          "lastName": "Perez",
                          "email": "%s",
                          "dni": "%s",
                          "phoneNumber": "1122334455",
                          "password": "secreta12"
                        }
                        """.formatted(email, dni))
                .when()
                .post("/users/register")
                .then()
                .statusCode(201)
                .body("password", equalTo(null))
                .body("account.cvu", matchesPattern("\\d{22}"))
                .body("account.alias", matchesPattern("[a-z]+\\.[a-z]+\\.[a-z]+"))
                .body("account.balance", anyOf(equalTo(0), equalTo(0.0f), equalTo(0.0)))
                .extract()
                .response();
        userId = registeredResponse.path("id");
        accountId = registeredResponse.path("account.id");
        EmailVerification.confirm(email, registeredResponse);
    }

    @Test
    @Order(2)
    void loginReturnsAToken() {
        token = given()
                .contentType(ContentType.JSON)
                .body("""
                        {"email":"%s","password":"secreta12"}
                        """.formatted(email))
                .when()
                .post("/auth/login")
                .then()
                .statusCode(200)
                .body("token", notNullValue())
                .extract()
                .path("token");
    }

    @Test
    @Order(3)
    void accountShowsTheBalance() {
        given()
                .header("Authorization", "Bearer " + token)
                .when()
                .get("/accounts/{id}", accountId)
                .then()
                .statusCode(200)
                .body("balance", anyOf(equalTo(0), equalTo(0.0f), equalTo(0.0)))
                .body("cvu", matchesPattern("\\d{22}"));
    }

    @Test
    @Order(4)
    void transactionsStartEmpty() {
        given()
                .header("Authorization", "Bearer " + token)
                .when()
                .get("/accounts/{id}/transactions", accountId)
                .then()
                .statusCode(200)
                .body("", empty());
    }

    @Test
    @Order(5)
    void transactionsAcceptALimit() {
        given()
                .header("Authorization", "Bearer " + token)
                .queryParam("limit", 5)
                .when()
                .get("/accounts/{id}/transactions", accountId)
                .then()
                .statusCode(200);
    }

    @Test
    @Order(6)
    void profileIncludesCvuAndAlias() {
        given()
                .header("Authorization", "Bearer " + token)
                .when()
                .get("/users/{id}", userId)
                .then()
                .statusCode(200)
                .body("email", equalTo(email))
                .body("cvu", matchesPattern("\\d{22}"))
                .body("alias", matchesPattern("[a-z]+\\.[a-z]+\\.[a-z]+"))
                .body("password", equalTo(null));
    }

    @Test
    @Order(7)
    void patchUpdatesTheProfile() {
        given()
                .header("Authorization", "Bearer " + token)
                .contentType(ContentType.JSON)
                .body("""
                        {"firstName":"Ana Maria","lastName":"Perez","phoneNumber":"1199887766"}
                        """)
                .when()
                .patch("/users/{id}", userId)
                .then()
                .statusCode(201)
                .body("firstName", equalTo("Ana Maria"));
    }

    @Test
    @Order(8)
    void patchUpdatesTheAlias() {
        given()
                .header("Authorization", "Bearer " + token)
                .contentType(ContentType.JSON)
                .body("""
                        {"alias":"%s"}
                        """.formatted(alias))
                .when()
                .patch("/accounts/{id}", accountId)
                .then()
                .statusCode(200)
                .body("alias", equalTo(alias));
    }

    @Test
    @Order(9)
    void createCardDiscardsTheCvv() {
        cardId = given()
                .header("Authorization", "Bearer " + token)
                .contentType(ContentType.JSON)
                .body("""
                        {
                          "number": "%s",
                          "holderName": "Ana Perez",
                          "expirationDate": "12/28",
                          "cvv": "123",
                          "type": "DEBIT"
                        }
                        """.formatted(cardNumber))
                .when()
                .post("/accounts/{id}/cards", accountId)
                .then()
                .statusCode(201)
                .body("cvv", equalTo(null))
                .body("accountId", equalTo(accountId))
                .extract()
                .path("id");
    }

    @Test
    @Order(10)
    void looseCardCreationIsNotAvailable() {
        given()
                .header("Authorization", "Bearer " + token)
                .contentType(ContentType.JSON)
                .body("""
                        {"number":"4000000000000002","holderName":"Ana Perez","expirationDate":"12/28","cvv":"123","type":"DEBIT"}
                        """)
                .when()
                .post("/cards")
                .then()
                .statusCode(405);
    }

    @Test
    @Order(11)
    void listCardsOfTheAccount() {
        given()
                .header("Authorization", "Bearer " + token)
                .when()
                .get("/cards/accounts/{accountId}/cards", accountId)
                .then()
                .statusCode(200)
                .body("", hasSize(1));
    }

    @Test
    @Order(12)
    void getOneCard() {
        given()
                .header("Authorization", "Bearer " + token)
                .when()
                .get("/cards/accounts/{accountId}/cards/{cardId}", accountId, cardId)
                .then()
                .statusCode(200)
                .body("number", equalTo(cardNumber));
    }

    @Test
    @Order(13)
    void deleteTheCard() {
        given()
                .header("Authorization", "Bearer " + token)
                .when()
                .delete("/cards/accounts/{accountId}/cards/{cardId}", accountId, cardId)
                .then()
                .statusCode(200)
                .body("message", equalTo("Tarjeta eliminada"));
    }

    @Test
    @Order(14)
    void logoutClosesTheSession() {
        given()
                .header("Authorization", "Bearer " + token)
                .when()
                .post("/user/logout")
                .then()
                .statusCode(200)
                .body("message", equalTo("Sesión cerrada"));
    }

    @Test
    @Order(15)
    void loggedOutTokenCannotReadTheAccount() {
        given()
                .header("Authorization", "Bearer " + token)
                .when()
                .get("/accounts/{id}", accountId)
                .then()
                .statusCode(403);
    }

    @Test
    @Order(16)
    void swaggerRespondsOnTheThreeServices() {
        given().when().get("http://localhost:8081/swagger-ui/index.html").then().statusCode(200);
        given().when().get("http://localhost:8082/swagger-ui/index.html").then().statusCode(200);
        given().when().get("http://localhost:8083/swagger-ui/index.html").then().statusCode(200);
    }

    @Test
    @Order(17)
    void accountWithoutTokenIsForbidden() {
        given()
                .when()
                .get("/accounts/1")
                .then()
                .statusCode(not(200));
    }
}
