package com.digitalmoneyhouse.smoke;

import io.restassured.RestAssured;
import io.restassured.http.ContentType;
import io.restassured.response.Response;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasSize;

@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class SprintFourSmokeTest {

    private static String emailA;
    private static String emailB;
    private static String aliasB;
    private static int accountA;
    private static int accountB;
    private static String tokenA;
    private static String tokenB;
    private static int cardId;
    private static int transferId;

    @BeforeAll
    static void pointAtTheGateway() {
        RestAssured.baseURI = "http://localhost:8080";
        long stamp = System.nanoTime();
        emailA = "s4a" + stamp + "@example.com";
        emailB = "s4b" + stamp + "@example.com";
    }

    @Test
    @Order(1)
    void registerTwoUsersAndFundTheOrigin() {
        accountA = register(emailA, 41);
        accountB = register(emailB, 43);
        tokenA = login(emailA);
        tokenB = login(emailB);
        aliasB = given()
                .header("Authorization", "Bearer " + tokenB)
                .when()
                .get("/accounts/{id}", accountB)
                .then()
                .statusCode(200)
                .extract()
                .path("alias");

        String cardNumber = String.format("%016d", Math.floorMod(System.nanoTime(), 10_000_000_000_000_000L));
        cardId = given()
                .header("Authorization", "Bearer " + tokenA)
                .contentType(ContentType.JSON)
                .body("""
                        {"number":"%s","holderName":"Ana Perez","expirationDate":"12/28","cvv":"123","type":"DEBIT"}
                        """.formatted(cardNumber))
                .when()
                .post("/cards")
                .then()
                .statusCode(201)
                .extract()
                .path("id");
        given()
                .header("Authorization", "Bearer " + tokenA)
                .contentType(ContentType.JSON)
                .body("{\"cardId\":" + cardId + "}")
                .when()
                .post("/accounts/{id}/cards", accountA)
                .then()
                .statusCode(201);
        given()
                .header("Authorization", "Bearer " + tokenA)
                .contentType(ContentType.JSON)
                .body("{\"amount\":80.00,\"cardId\":" + cardId + ",\"description\":\"Fondo\"}")
                .when()
                .post("/accounts/{id}/transferences", accountA)
                .then()
                .statusCode(201)
                .body("type", equalTo("INGRESO"));
    }

    @Test
    @Order(2)
    void transferToAnAliasReturns200() {
        transferId = given()
                .header("Authorization", "Bearer " + tokenA)
                .contentType(ContentType.JSON)
                .body("{\"amount\":30.00,\"description\":\"Alquiler\"}")
                .when()
                .post("/accounts/{id}/transferences/{destination}", accountA, aliasB)
                .then()
                .statusCode(200)
                .body("type", equalTo("SALIENTE"))
                .body("destinationAlias", equalTo(aliasB))
                .extract()
                .path("id");
    }

    @Test
    @Order(6)
    void receiptPdfMatchesTheTransferDetail() {
        given()
                .header("Authorization", "Bearer " + tokenA)
                .when()
                .get("/accounts/{id}/activity/transferences/{transferId}", accountA, transferId)
                .then()
                .statusCode(200)
                .body("description", equalTo("Alquiler"))
                .body("destinationAlias", equalTo(aliasB))
                .body("amount", equalTo(30.00f));

        byte[] pdf = given()
                .header("Authorization", "Bearer " + tokenA)
                .when()
                .get("/accounts/{id}/activity/transferences/{transferId}/receipt", accountA, transferId)
                .then()
                .statusCode(200)
                .contentType("application/pdf")
                .extract()
                .asByteArray();
        String document = new String(pdf, java.nio.charset.StandardCharsets.ISO_8859_1);
        org.junit.jupiter.api.Assertions.assertTrue(document.startsWith("%PDF"));
        org.junit.jupiter.api.Assertions.assertTrue(document.contains("Alquiler"));
        org.junit.jupiter.api.Assertions.assertTrue(document.contains(aliasB));
    }

    @Test
    @Order(3)
    void lastRecipientsIncludeTheDestination() {
        given()
                .header("Authorization", "Bearer " + tokenA)
                .when()
                .get("/accounts/{id}/transferences", accountA)
                .then()
                .statusCode(200)
                .body("", hasSize(1))
                .body("[0].alias", equalTo(aliasB));
    }

    @Test
    @Order(4)
    void unknownDestinationIsBadRequest() {
        given()
                .header("Authorization", "Bearer " + tokenA)
                .contentType(ContentType.JSON)
                .body("{\"amount\":1.00}")
                .when()
                .post("/accounts/{id}/transferences/{destination}", accountA, "no.existe.aca")
                .then()
                .statusCode(400);
    }

    @Test
    @Order(5)
    void insufficientFundsAreGone() {
        given()
                .header("Authorization", "Bearer " + tokenA)
                .contentType(ContentType.JSON)
                .body("{\"amount\":999999.99}")
                .when()
                .post("/accounts/{id}/transferences/{destination}", accountA, aliasB)
                .then()
                .statusCode(410)
                .body("message", equalTo("Fondos insuficientes"));
    }

    private static int register(String email, int salt) {
        String dni = String.format("%08d", Math.floorMod(email.hashCode() + salt, 100_000_000));
        Response registered = given()
                .contentType(ContentType.JSON)
                .body("""
                        {"firstName":"Ana","lastName":"Perez","email":"%s","dni":"%s","phoneNumber":"1122334455","password":"secreta12"}
                        """.formatted(email, dni))
                .when()
                .post("/users/register")
                .then()
                .statusCode(201)
                .extract()
                .response();
        EmailVerification.confirm(email, registered);
        return registered.path("account.id");
    }

    private static String login(String email) {
        return given()
                .contentType(ContentType.JSON)
                .body("{\"email\":\"" + email + "\",\"password\":\"secreta12\"}")
                .when()
                .post("/auth/login")
                .then()
                .statusCode(200)
                .extract()
                .path("token");
    }
}
