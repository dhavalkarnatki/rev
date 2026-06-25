package com.pms.selfservice.integration.ai;

import com.pms.selfservice.domain.model.AgentContext;
import com.pms.selfservice.service.XsltTransformService;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class XsltFallbackGeneratorTest {

    @Test
    void generatesValidStylesheetWhenTemplateProvided() {
        String template = """
            <root>
              <record>
                <a><b>1</b></a>
              </record>
            </root>
            """;

        AgentContext ctx = AgentContext.builder()
            .submissionId("s1")
            .outputTemplateFileName("out.xml")
            .outputTemplateContent(template)
            .build();

        String xslt = XsltFallbackGenerator.generate(ctx);
        assertNotNull(xslt);
        assertTrue(xslt.contains("<xsl:stylesheet"), "Must contain stylesheet element");
        assertTrue(xslt.contains("<root>"), "Must contain root element from template");
    }

    @Test
    void generatedStylesheetHasCanonicalNamespaces() {
        String template = "<canonical><reservation><id/></reservation></canonical>";
        AgentContext ctx = AgentContext.builder()
            .submissionId("s2")
            .outputTemplateContent(template)
            .build();

        String xslt = XsltFallbackGenerator.generate(ctx);
        assertAll("Canonical namespace declarations",
            () -> assertTrue(xslt.contains("xmlns:xs=\"http://www.w3.org/2001/XMLSchema\""),
                "Must have xmlns:xs"),
            () -> assertTrue(xslt.contains("xmlns:fn=\"http://www.w3.org/2005/xpath-functions\""),
                "Must have xmlns:fn"),
            () -> assertTrue(xslt.contains("exclude-result-prefixes=\"xs fn\""),
                "Must have exclude-result-prefixes"),
            () -> assertTrue(xslt.contains("encoding=\"UTF-8\""),
                "xsl:output must have encoding=UTF-8"),
            () -> assertTrue(xslt.contains("xsl:strip-space"),
                "Must have xsl:strip-space")
        );
    }

    @Test
    void minimalSkeletonHasCanonicalNamespaces() {
        // null context → minimal skeleton
        String xslt = XsltFallbackGenerator.generate(null);
        assertAll("Minimal skeleton namespace declarations",
            () -> assertTrue(xslt.contains("xmlns:xs="), "Minimal skeleton must have xmlns:xs"),
            () -> assertTrue(xslt.contains("xmlns:fn="), "Minimal skeleton must have xmlns:fn"),
            () -> assertTrue(xslt.contains("exclude-result-prefixes="), "Minimal skeleton must have exclude-result-prefixes"),
            () -> assertTrue(xslt.contains("<xsl:template match=\"/\">"), "Minimal skeleton must use source-driven root template"),
            () -> assertTrue(xslt.contains("<xsl:template name=\"xsl:initial-template\">"),
                "Minimal skeleton must expose Saxon initial-template entry point"),
            () -> assertTrue(xslt.contains("<xsl:param name=\"sourceNode\"/>"),
                "Initial template must accept sourceNode parameter"),
            () -> assertTrue(xslt.contains("<xsl:apply-templates select=\"$sourceNode\"/>"),
                "Initial template must delegate only when a source node is supplied")
        );
    }

    @Test
    void generatesSkeletonWhenNoTemplateProvided() {
        AgentContext ctx = AgentContext.builder().submissionId("s3").build();
        String xslt = XsltFallbackGenerator.generate(ctx);
        assertNotNull(xslt);
        assertTrue(xslt.contains("<xsl:stylesheet"));
        assertTrue(xslt.contains("<xsl:template match=\"/\">"));
        assertTrue(xslt.contains("<xsl:template name=\"xsl:initial-template\">"));
        assertTrue(xslt.contains("<xsl:param name=\"sourceNode\"/>"));
        assertFalse(xslt.contains("<xsl:apply-templates select=\"/\"/>"));
    }

    @Test
    void mapsOutputElementsFromRawJsonSampleFields() {
        String rawJson = """
            {"reservationId":"A123","guestName":"John Doe","checkIn":"2026-06-01","checkOut":"2026-06-05"}
            """;
        String template = """
            <reservation>
              <reservationId/>
              <guestName/>
              <checkInDate/>
              <checkOutDate/>
            </reservation>
            """;

        AgentContext ctx = AgentContext.builder()
            .submissionId("s4")
            .sampleContent(rawJson)
            .outputTemplateContent(template)
            .build();

        String xslt = XsltFallbackGenerator.generate(ctx);

        assertAll("Raw JSON fields should be used as XPath sources",
            () -> assertTrue(xslt.contains("normalize-space(/root/reservationId)")),
            () -> assertTrue(xslt.contains("normalize-space(/root/guestName)")),
            () -> assertTrue(xslt.contains("normalize-space(/root/checkIn)")),
            () -> assertTrue(xslt.contains("normalize-space(/root/checkOut)")),
            () -> assertFalse(xslt.contains("AGILSYS_ACCOUNT")),
            () -> assertFalse(xslt.contains("GOLF_RESERVATION_STATUS_CODE_RESERVED"))
        );
    }

    @Test
    void generatedXsltTransformsRawJsonValuesIntoTemplateOutput() throws Exception {
        String rawJson = """
            {"reservationId":"A123","guestName":"John Doe","checkIn":"2026-06-01","checkOut":"2026-06-05"}
            """;
        String template = """
            <reservation>
              <reservationId/>
              <guestName/>
              <checkInDate/>
              <checkOutDate/>
            </reservation>
            """;

        AgentContext ctx = AgentContext.builder()
            .submissionId("s5")
            .sampleContent(rawJson)
            .outputTemplateContent(template)
            .build();

        String xslt = XsltFallbackGenerator.generate(ctx);
        String output = new XsltTransformService().applyXsltToJson(rawJson, xslt);

        assertAll("Transformed output should contain raw input values",
            () -> assertTrue(output.contains("<reservationId>A123</reservationId>")),
            () -> assertTrue(output.contains("<guestName>John Doe</guestName>")),
            () -> assertTrue(output.contains("<checkInDate>2026-06-01</checkInDate>")),
            () -> assertTrue(output.contains("<checkOutDate>2026-06-05</checkOutDate>"))
        );
    }

    @Test
    void referenceXsltKeyBasedJsonStyleUsesRawJsonKeysNotHardcodedValues() {
        String rawJson = """
            {
              "reservationId": "R100",
              "players": [
                {"bookingStatus": "BOOKED", "firstName": "John", "lastName": "Doe"}
              ]
            }
            """;
        String outputTemplate = """
            <map>
              <reservationId/>
              <statusCode/>
              <firstName/>
              <lastName/>
            </map>
            """;
        String referenceXslt = """
            <xsl:stylesheet version="3.0"
                xmlns:xsl="http://www.w3.org/1999/XSL/Transform"
                xmlns:fn="http://www.w3.org/2005/xpath-functions">
              <xsl:template name="resultMessage" match="/">
                <xsl:for-each select="$resultXML/fn:array/fn:map">
                  <xsl:for-each select="*[@key='players']/fn:map">
                    <xsl:when test="upper-case(*[@key='bookingStatus']) = 'BOOKED'"/>
                  </xsl:for-each>
                </xsl:for-each>
              </xsl:template>
            </xsl:stylesheet>
            """;

        AgentContext ctx = AgentContext.builder()
            .submissionId("s6")
            .sampleContent(rawJson)
            .outputTemplateContent(outputTemplate)
            .referenceXsltContent(referenceXslt)
            .build();

        String xslt = XsltFallbackGenerator.generate(ctx);

        assertAll("Reference style should be reused with raw JSON keys",
            () -> assertTrue(xslt.contains("<xsl:stylesheet version=\"3.0\"")),
            () -> assertTrue(xslt.contains("<xsl:param name=\"payload\"/>")),
            () -> assertTrue(xslt.contains("json-to-xml($payload)")),
            () -> assertTrue(xslt.contains("name=\"resultMessage\"")),
            () -> assertTrue(xslt.contains("<xsl:template name=\"xsl:initial-template\">")),
            () -> assertTrue(xslt.contains("<xsl:call-template name=\"resultMessage\"/>")),
            () -> assertFalse(xslt.contains("sourceNode")),
            () -> assertTrue(xslt.contains("$resultXML/fn:map/*[@key='reservationId']")),
            () -> assertTrue(xslt.contains("*[@key='players']/fn:map")),
            () -> assertTrue(xslt.contains("*[@key='bookingStatus']")),
            () -> assertTrue(xslt.contains("*[@key='firstName']")),
            () -> assertTrue(xslt.contains("*[@key='lastName']")),
            () -> assertFalse(xslt.contains("AGILSYS_ACCOUNT"))
        );
    }

    @Test
    void golfReferenceStyleGeneratesPayloadDrivenClientMappingFromRawKeys() {
        String rawJson = """
            [
              {
                "tenantId": "9999",
                "propertyCode": "ValleyGolfClub",
                "courseName": "The Wedge",
                "scheduleDate": "2025-05-06",
                "scheduleTime": "07:15",
                "startHole": "1",
                "numberOfHoles": "18",
                "noofPlayers": "2",
                "players": [
                  {
                    "bookingStatus": "BOOKED",
                    "confirmationNumber": "CN9GMF3H9998",
                    "bookingType": "Individual",
                    "bookingSource": "Online",
                    "guaranteeCode": "CreditCard",
                    "profileId": "DUMMY-PROFILE-3",
                    "title": "Mr",
                    "firstName": "FirstName3",
                    "lastName": "LastName3",
                    "gender": "M",
                    "dateOfBirth": "1981-03-27",
                    "vipStatus": "vvip",
                    "emails": [{"email": "user3@example.com", "type": "Personal", "isDefault": true}],
                    "phones": [{"phoneNumber": "9000000030", "type": "Mobile", "isDefault": true}],
                    "addresses": [{"city": "CityX", "state": "StateX", "countryCode": "CountryX", "zip": "000000", "isDefault": true}],
                    "policies": [
                      {"typeId": 1, "name": "NoShow Policy", "policyDescription": "Noshow policy"},
                      {"typeId": 2, "name": "Cancellation Policy", "policyDescription": "Cancellation policy"}
                    ],
                    "rateType": "GuestRateType",
                    "totalFee": "250.00",
                    "tax": "11.00",
                    "playerComments": "player comments",
                    "createdAt": "2024-05-25T14:30:00Z",
                    "createdBy": "username",
                    "lastUpdatedAt": "2015-08-11T20:52:01.132Z",
                    "lastUpdatedBy": "username"
                  }
                ]
              }
            ]
            """;
        String outputTemplate = """
            <root>
              <record>
                <golfReservationUpdatedEvent>
                  <golfReservation>
                    <id>
                      <accountId>AGILSYS_ACCOUNT</accountId>
                      <sourceSystemGolfReservationId>CN9GMF3H9998</sourceSystemGolfReservationId>
                    </id>
                    <sourceSystemCreatedAt>2024-05-25T14:30:00Z</sourceSystemCreatedAt>
                    <sourceSystemLastModifiedAt>2015-08-11T20:52:01.132Z</sourceSystemLastModifiedAt>
                    <statusCode>GOLF_RESERVATION_STATUS_CODE_RESERVED</statusCode>
                    <market>Individual</market>
                    <reservationSource>Online</reservationSource>
                    <requestedBy>
                      <id><sourceSystemProfileId>DUMMY-PROFILE-3</sourceSystemProfileId></id>
                      <firstName>FirstName3</firstName>
                      <lastName>FirstName3</lastName>
                      <gender>PROFILE_GENDER_MALE</gender>
                      <dateOfBirthYear>1981</dateOfBirthYear>
                      <emailAddresses><emailAddresses><emailAddress><id><emailAddress>user3@example.com</emailAddress></id></emailAddress></emailAddresses></emailAddresses>
                      <phoneNumbers><phoneNumbers><phoneNumber><id><phoneNumber>9000000030</phoneNumber></id></phoneNumber></phoneNumbers></phoneNumbers>
                    </requestedBy>
                    <teeTimes>
                      <teeTimes>
                        <golfCourse>The Wedge</golfCourse>
                        <courseStartingArea>Hole 1</courseStartingArea>
                        <numberOfHoles>18</numberOfHoles>
                        <startAt>2025-05-06T07:15:00Z</startAt>
                        <rateCode>GuestRateType</rateCode>
                        <policies>
                          <policies>
                            <text>Noshow policy</text>
                          </policies>
                        </policies>
                      </teeTimes>
                    </teeTimes>
                  </golfReservation>
                </golfReservationUpdatedEvent>
              </record>
            </root>
            """;
        String referenceXslt = """
            <xsl:transform xmlns:xsl="http://www.w3.org/1999/XSL/Transform"
                xmlns:fn="http://www.w3.org/2005/xpath-functions" version="3.0">
              <xsl:param name="payload"/>
              <xsl:variable name="resultXML" select="json-to-xml($payload)"/>
              <xsl:template name="xsl:initial-template"><xsl:call-template name="resultMessage"/></xsl:template>
              <xsl:template name="resultMessage" match="/">
                <xsl:for-each select="$resultXML/fn:array/fn:map">
                  <xsl:variable name="reservationData" select="."/>
                  <xsl:for-each select="*[@key='players']/fn:map">
                    <xsl:variable name="currentPlayer" select="."/>
                  </xsl:for-each>
                </xsl:for-each>
              </xsl:template>
            </xsl:transform>
            """;

        AgentContext ctx = AgentContext.builder()
            .submissionId("golf")
            .sampleContent(rawJson)
            .outputTemplateContent(outputTemplate)
            .referenceXsltContent(referenceXslt)
            .build();

        String xslt = XsltFallbackGenerator.generate(ctx);

        assertAll("Golf mapping XSLT should follow reference runtime style and map from raw keys",
            () -> assertTrue(xslt.contains("<xsl:param name=\"payload\"/>")),
            () -> assertTrue(xslt.contains("<xsl:variable name=\"resultXML\" select=\"json-to-xml($payload)\"/>")),
            () -> assertTrue(xslt.contains("<xsl:call-template name=\"resultMessage\"/>")),
            () -> assertTrue(xslt.contains("<xsl:for-each select=\"$resultXML/fn:array/fn:map\">")),
            () -> assertTrue(xslt.contains("<xsl:for-each select=\"*[@key='players']/fn:map\">")),
            () -> assertTrue(xslt.contains("$reservationData/*[@key='tenantId']")),
            () -> assertTrue(xslt.contains("*[@key='confirmationNumber']")),
            () -> assertTrue(xslt.contains("*[@key='profileId']")),
            () -> assertTrue(xslt.contains("*[@key='firstName']")),
            () -> assertTrue(xslt.contains("*[@key='lastName']")),
            () -> assertTrue(xslt.contains("*[@key='emails']/fn:map/*[@key='email']")),
            () -> assertTrue(xslt.contains("*[@key='phones']/fn:map/*[@key='phoneNumber']")),
            () -> assertTrue(xslt.contains("<xsl:template name=\"collectText\">")),
            () -> assertTrue(xslt.contains("<xsl:call-template name=\"emitText\">")),
            () -> assertTrue(xslt.contains("select=\"*[@key='policies']/fn:map/*[@key='policyDescription']\"")
                || xslt.contains("select=\"*[@key='policies']/fn:map/*[@key='name']\"")),
            () -> assertFalse(xslt.contains("string-join(")),
            () -> assertFalse(xslt.contains(" ! string(.)")),
            () -> assertFalse(xslt.contains("for $value in")),
            () -> assertFalse(xslt.contains("normalize-space(*[@key='policies']/fn:map/*[@key='name'])")),
            () -> assertFalse(xslt.contains("normalize-space(*[@key='policies']/fn:map/*[@key='policyDescription'])")),
            () -> assertTrue(xslt.contains("$reservationData/*[@key='courseName']")),
            () -> assertTrue(xslt.contains("$reservationData/*[@key='scheduleDate']")),
            () -> assertTrue(xslt.contains("$reservationData/*[@key='scheduleTime']")),
            () -> assertFalse(xslt.contains("AGILSYS_ACCOUNT")),
            () -> assertFalse(xslt.contains("CN9GMF3H9998</")),
            () -> assertFalse(xslt.contains("FirstName3</"))
        );
    }
}

