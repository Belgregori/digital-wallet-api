package com.digitalmoneyhouse.smoke;

import io.restassured.RestAssured;
import io.restassured.http.ContentType;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.notNullValue;

@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class SprintThreeSmokeTest {

    private static String email;
    private static String cardNumber;
    private static int accountId;
    private static String token;
    private static int cardId;
    private static int transferenceId;

    @BeforeAll
    static void pointAtTheGateway() {
        RestAssured.baseURI = "http://localhost:8080";
        email = "sprint3" + System.nanoTime() + "@example.com";
        cardNumber = String.format("%016d", Math.floorMod(System.nanoTime(), 10_000_000_000_000_000L));
    }

    @Test
    @Order(1)
    void registerAndLogin() {
        String dni = String.format("%08d", Math.floorMod(System.nanoTime(), 100_000_000L));
        var registered = given()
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
                .extract()
                .response();
        accountId = registered.path("account.id");
        EmailVerification.confirm(email, registered);

        token = given()
                .contentType(ContentType.JSON)
                .body("""
                        {"email":"%s","password":"secreta12"}
                        """.formatted(email))
                .when()
                .post("/auth/login")
                .then()
                .statusCode(200)
                .extract()
                .path("token");
    }

    @Test
    @Order(2)
    void createAndAssociateACard() {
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
                .post("/cards")
                .then()
                .statusCode(201)
                .extract()
                .path("id");

        given()
                .header("Authorization", "Bearer " + token)
                .contentType(ContentType.JSON)
                .body("""
                        {"cardId": %d}
                        """.formatted(cardId))
                .when()
                .post("/accounts/{id}/cards", accountId)
                .then()
                .statusCode(201);
    }

    @Test
    @Order(3)
    void listCardsOfTheUser() {
        given()
                .header("Authorization", "Bearer " + token)
                .when()
                .get("/cards")
                .then()
                .statusCode(200)
                .body("id", hasSize(1));
    }

    @Test
    @Order(4)
    void depositFromTheCard() {
        transferenceId = given()
                .header("Authorization", "Bearer " + token)
                .contentType(ContentType.JSON)
                .body("""
                        {"amount": 150.50, "cardId": %d, "description": "Ingreso de prueba"}
                        """.formatted(cardId))
                .when()
                .post("/accounts/{id}/transferences", accountId)
                .then()
                .statusCode(201)
                .body("type", equalTo("INGRESO"))
                .body("amount", equalTo(150.50f))
                .body("cardId", equalTo(cardId))
                .extract()
                .path("id");
    }

    @Test
    @Order(5)
    void activityListsTheDepositFirst() {
        given()
                .header("Authorization", "Bearer " + token)
                .when()
                .get("/accounts/{id}/activity", accountId)
                .then()
                .statusCode(200)
                .body("", hasSize(1))
                .body("[0].id", equalTo(transferenceId))
                .body("[0].description", equalTo("Ingreso de prueba"));
    }

    @Test
    @Order(6)
    void transferenceDetailMatchesTheDeposit() {
        given()
                .header("Authorization", "Bearer " + token)
                .when()
                .get("/accounts/{id}/activity/transferences/{transferenceId}", accountId, transferenceId)
                .then()
                .statusCode(200)
                .body("id", equalTo(transferenceId))
                .body("accountId", equalTo(accountId));
    }

    @Test
    @Order(7)
    void balanceIncludesTheDeposit() {
        given()
                .header("Authorization", "Bearer " + token)
                .when()
                .get("/accounts/{id}", accountId)
                .then()
                .statusCode(200)
                .body("balance", equalTo(150.50f));
    }

    @Test
    @Order(8)
    void invalidAmountIsBadRequest() {
        given()
                .header("Authorization", "Bearer " + token)
                .contentType(ContentType.JSON)
                .body("""
                        {"amount": 0, "cardId": %d}
                        """.formatted(cardId))
                .when()
                .post("/accounts/{id}/transferences", accountId)
                .then()
                .statusCode(400);
    }

    @Test
    @Order(9)
    void missingAccountIsNotFound() {
        given()
                .header("Authorization", "Bearer " + token)
                .when()
                .get("/accounts/999999/activity")
                .then()
                .statusCode(404);
    }

    @Test
    @Order(10)
    void missingTransferenceIsNotFound() {
        given()
                .header("Authorization", "Bearer " + token)
                .when()
                .get("/accounts/{id}/activity/transferences/999999", accountId)
                .then()
                .statusCode(404);
    }

    @Test
    @Order(11)
    void activityWithoutTokenIsForbidden() {
        given()
                .when()
                .get("/accounts/{id}/activity", accountId)
                .then()
                .statusCode(403)
                .body("status", notNullValue());
    }
}
