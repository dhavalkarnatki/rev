package com.pms.selfservice.integration.ai;

/**
 * Generates a comprehensive, well-commented SAMPLE XSLT reference file.
 *
 * <p>The sample XSLT is intended to be downloaded by the user in Step 2 as a starting
 * point / reference guide when writing a custom XSLT mapping for their raw JSON/CSV
 * input and a user-provided output template.</p>
 *
 * <p>Key features of the generated sample:</p>
 * <ul>
 *   <li>Declares the canonical XSLT namespaces including {@code xmlns:xs} for XSD types</li>
 *   <li>Uses a source-driven {@code match="/"} root template so XPath expressions such as
 *       {@code /root/...} always have a context item</li>
 *   <li>Documents the JSON→XML conversion rules so the developer knows the expected input shape</li>
 *   <li>Shows common transformation patterns: date splitting, status mapping, attribute output,
 *       conditional logic, and string normalisation</li>
 *   <li>Every section has TODO markers showing exactly where to substitute real source field paths</li>
 * </ul>
 */
public final class SampleXsltGenerator {

    private SampleXsltGenerator() {}

    /**
     * Returns a complete sample/reference XSLT 1.0 stylesheet as a UTF-8 string.
     */
    public static String generate() {
        return """
<?xml version="1.0" encoding="UTF-8"?>
<!--
  ╔══════════════════════════════════════════════════════════════════════════════╗
  ║              SAMPLE / REFERENCE XSLT TRANSFORMATION TEMPLATE               ║
  ║                  PMS Onboarding — Self-Service UI                          ║
  ╚══════════════════════════════════════════════════════════════════════════════╝

  PURPOSE
  ───────
  Use this file as a reference when writing a custom XSLT mapping for:
    • Your raw source file  (JSON / CSV / TXT)
    • Your output template  (the canonical XML structure you want to produce)

  HOW THE PIPELINE WORKS
  ──────────────────────
  1. Upload your raw JSON file in Step 2 (Analyze Sample File).
  2. Upload your output template XML in Step 2 (Output Template).
  3. Click "Analyze & Generate XSLT" — the AI generates an XSLT using both files.
  4. Download the generated XSLT and refine it manually using this file as a guide.
  5. Test your XSLT in Step 4 (Apply XSLT to JSON) — a live output preview is shown.

  JSON → XML CONVERSION RULES  (applied automatically by the backend before XSLT runs)
  ─────────────────────────────────────────────────────────────────────────────────────
  Your raw JSON is automatically converted to XML before this XSLT is applied.
  The conversion follows these rules so your XPath expressions must use them:

    • The converted XML always has <root> as the document element.
    • JSON objects  →  XML child elements  (key becomes element name)
    • JSON arrays   →  repeated elements with the same name as the parent key
    • JSON null     →  empty self-closing element  <fieldName/>
    • CSV input     →  <root><row><col1>…</col1><col2>…</col2></row></root>

  EXAMPLE:  JSON                       CONVERTED XML
  ─────────────────────────────────────────────────
    {                                  <root>
      "reservationId": "R001",           <reservationId>R001</reservationId>
      "guest": {                         <guest>
        "firstName": "Jane",               <firstName>Jane</firstName>
        "lastName": "Doe"                  <lastName>Doe</lastName>
      },                               </guest>
      "tags": ["VIP","Golf"]             <tags>VIP</tags>
    }                                    <tags>Golf</tags>
                                       </root>

  NAMESPACE DECLARATIONS
  ──────────────────────
  xmlns:xsl  — XSLT processor instructions  (REQUIRED)
  xmlns:xs   — XML Schema types, e.g. xs:string, xs:date  (used in assertions/casts)
  xmlns:fn   — XPath 2.0/3.0 functions  (available when using Saxon or similar)
  exclude-result-prefixes — prevents xmlns:xs and xmlns:fn leaking into output XML
-->
<xsl:stylesheet version="1.0"
    xmlns:xsl="http://www.w3.org/1999/XSL/Transform"
    xmlns:xs="http://www.w3.org/2001/XMLSchema"
    xmlns:fn="http://www.w3.org/2005/xpath-functions"
    exclude-result-prefixes="xs fn">

  <!--
    xsl:output — controls the serialisation of the result tree.
    method="xml"    → well-formed XML output
    indent="yes"    → human-readable indentation
    encoding="UTF-8"→ explicit UTF-8 output encoding
  -->
  <xsl:output method="xml" indent="yes" encoding="UTF-8"/>

  <!-- Strip insignificant whitespace from source XML for cleaner XPath results -->
  <xsl:strip-space elements="*"/>


  <!-- ══════════════════════════════════════════════════════════════════════
       GLOBAL VARIABLES
       Define variables for values you need in multiple places.
       Adjust the XPath expressions to match YOUR source JSON field names.
       ══════════════════════════════════════════════════════════════════════ -->

  <!-- Property / venue code — often at the root or repeated in every record -->
  <xsl:variable name="propertyCode"  select="normalize-space(/root/propertyCode)"/>
  <!-- TODO: Replace 'propertyCode' with your actual JSON field name -->

  <!-- Date and time may be stored as separate fields; combine into ISO-8601 -->
  <xsl:variable name="scheduleDate"  select="normalize-space(/root/scheduleDate)"/>
  <xsl:variable name="scheduleTime"  select="normalize-space(/root/scheduleTime)"/>
  <!-- Produces  2026-06-10T14:00:00Z  when date=2026-06-10 and time=14:00:00 -->
  <xsl:variable name="scheduledIso"  select="concat($scheduleDate, 'T', $scheduleTime, 'Z')"/>


  <!-- ══════════════════════════════════════════════════════════════════════
       ROOT TEMPLATE — ENTRY POINT
       ─────────────────────────────────────────────────────────────────────
       IMPORTANT: This template intentionally uses ONLY match="/".
         match="/"                  → triggered when processor has an XML source doc

       Do NOT add name="xsl:initial-template" to this source-dependent template.
       Saxon callTemplate()/(-it) starts without a context item, so /root paths fail
       with "Finding root of tree: the context item is absent".
       ══════════════════════════════════════════════════════════════════════ -->
  <xsl:template match="/">

    <!--
      OUTPUT ROOT ELEMENT
      Replace <canonical> with the root element name from YOUR output template.
    -->
    <canonical>

      <reservations>
        <!--
          ITERATION PATTERN
          ─────────────────
          Use xsl:for-each to loop over repeated records.
          Adjust the select path to match where your records live in the converted XML.

          Examples:
            /root/reservation           — top-level array called "reservation"
            /root/reservations/item     — nested under "reservations", each item is "item"
            /root/data/bookings/booking — deeper nesting
        -->
        <xsl:for-each select="/root/reservations/reservation">
          <!-- TODO: Replace path above with your actual record path -->

          <reservation>

            <!-- ─── IDENTIFIERS ─────────────────────────────────────────── -->

            <reservationId>
              <xsl:value-of select="normalize-space(reservationId)"/>
              <!-- TODO: Replace 'reservationId' with your source field name -->
            </reservationId>

            <propertyCode>
              <!--
                CONDITIONAL PATTERN
                ───────────────────
                Use xsl:choose to handle missing values or apply fallbacks.
              -->
              <xsl:choose>
                <xsl:when test="normalize-space(propertyCode) != ''">
                  <xsl:value-of select="normalize-space(propertyCode)"/>
                </xsl:when>
                <xsl:otherwise>
                  <!-- Fallback to the global variable defined above -->
                  <xsl:value-of select="$propertyCode"/>
                </xsl:otherwise>
              </xsl:choose>
              <!-- TODO: Adjust 'propertyCode' to your actual field name -->
            </propertyCode>

            <!-- ─── STATUS MAPPING ──────────────────────────────────────── -->

            <status>
              <!--
                VALUE MAPPING PATTERN
                ──────────────────────
                Map raw status codes from your source to canonical output values.
                Add or remove xsl:when blocks to match YOUR system's status codes.
              -->
              <xsl:variable name="srcStatus" select="normalize-space(status)"/>
              <!-- TODO: Replace 'status' with your actual status field name -->
              <xsl:choose>
                <xsl:when test="$srcStatus = 'BOOKED'">CONFIRMED</xsl:when>
                <xsl:when test="$srcStatus = 'CONFIRMED'">CONFIRMED</xsl:when>
                <xsl:when test="$srcStatus = 'CANCELLED'">CANCELLED</xsl:when>
                <xsl:when test="$srcStatus = 'CANCELED'">CANCELLED</xsl:when>
                <xsl:when test="$srcStatus = 'CHECKED_IN'">IN_HOUSE</xsl:when>
                <xsl:when test="$srcStatus = 'CHECKED_OUT'">CHECKED_OUT</xsl:when>
                <xsl:when test="$srcStatus = 'NO_SHOW'">NO_SHOW</xsl:when>
                <xsl:otherwise>
                  <!-- Pass through unknown values as-is and flag with a comment -->
                  <xsl:value-of select="$srcStatus"/>
                  <!-- TODO: Map unknown status '<xsl:value-of select="$srcStatus"/>' -->
                </xsl:otherwise>
              </xsl:choose>
            </status>

            <!-- ─── DATES ────────────────────────────────────────────────── -->

            <checkInDate>
              <xsl:value-of select="normalize-space(checkInDate)"/>
              <!-- TODO: Replace 'checkInDate' — expected format: YYYY-MM-DD -->
            </checkInDate>

            <checkOutDate>
              <xsl:value-of select="normalize-space(checkOutDate)"/>
              <!-- TODO: Replace 'checkOutDate' — expected format: YYYY-MM-DD -->
            </checkOutDate>

            <!--
              DATE-SPLITTING PATTERN
              ──────────────────────
              If your source stores a datetime like "2026-06-10T14:00:00Z"
              and your output needs only the date portion:
            -->
            <createdDate>
              <xsl:variable name="rawDt" select="normalize-space(createdAt)"/>
              <!-- TODO: Replace 'createdAt' with your datetime field name -->
              <xsl:choose>
                <xsl:when test="contains($rawDt, 'T')">
                  <!-- Extract date part before the 'T' separator -->
                  <xsl:value-of select="substring-before($rawDt, 'T')"/>
                </xsl:when>
                <xsl:otherwise>
                  <xsl:value-of select="$rawDt"/>
                </xsl:otherwise>
              </xsl:choose>
            </createdDate>

            <!-- ─── GUEST / PROFILE ──────────────────────────────────────── -->

            <guest>
              <firstName>
                <xsl:value-of select="normalize-space(guest/firstName)"/>
                <!-- TODO: Adjust path — e.g. guestFirstName / profile/first -->
              </firstName>
              <lastName>
                <xsl:value-of select="normalize-space(guest/lastName)"/>
              </lastName>
              <email>
                <xsl:value-of select="normalize-space(guest/email)"/>
              </email>

              <!--
                GENDER MAPPING PATTERN
                ──────────────────────
              -->
              <gender>
                <xsl:variable name="g" select="normalize-space(guest/gender)"/>
                <!-- TODO: Adjust 'guest/gender' to match your source field -->
                <xsl:choose>
                  <xsl:when test="$g = 'M' or $g = 'MALE'">PROFILE_GENDER_MALE</xsl:when>
                  <xsl:when test="$g = 'F' or $g = 'FEMALE'">PROFILE_GENDER_FEMALE</xsl:when>
                  <xsl:otherwise>PROFILE_GENDER_UNSPECIFIED</xsl:otherwise>
                </xsl:choose>
              </gender>

              <!--
                DATE-OF-BIRTH SPLITTING PATTERN
                ─────────────────────────────────
                Some target schemas need year/month/day as separate elements.
              -->
              <dateOfBirthYear>
                <xsl:variable name="dob" select="normalize-space(guest/dateOfBirth)"/>
                <!-- TODO: Adjust 'guest/dateOfBirth' — expected format: YYYY-MM-DD -->
                <xsl:value-of select="substring($dob, 1, 4)"/>
              </dateOfBirthYear>
              <dateOfBirthMonth>
                <xsl:variable name="dob" select="normalize-space(guest/dateOfBirth)"/>
                <xsl:value-of select="substring($dob, 6, 2)"/>
              </dateOfBirthMonth>
              <dateOfBirthDay>
                <xsl:variable name="dob" select="normalize-space(guest/dateOfBirth)"/>
                <xsl:value-of select="substring($dob, 9, 2)"/>
              </dateOfBirthDay>
            </guest>

            <!-- ─── ROOM / RATE ───────────────────────────────────────────── -->

            <roomTypeCode>
              <xsl:value-of select="normalize-space(roomTypeCode)"/>
              <!-- TODO: Map room type codes if your system uses different values -->
            </roomTypeCode>

            <ratePlanCode>
              <xsl:value-of select="normalize-space(ratePlanCode)"/>
            </ratePlanCode>

            <!-- ─── AMOUNTS / CURRENCY ────────────────────────────────────── -->

            <!--
              XML ATTRIBUTE OUTPUT PATTERN
              ─────────────────────────────
              Use xsl:attribute to add attributes to output elements.
              The xsl:attribute instruction MUST appear before any text content.
            -->
            <totalAmount>
              <xsl:attribute name="currency">
                <xsl:value-of select="normalize-space(currency)"/>
                <!-- TODO: Replace 'currency' with your source currency field -->
              </xsl:attribute>
              <xsl:value-of select="normalize-space(totalAmount)"/>
              <!-- TODO: Replace 'totalAmount' with your source amount field -->
            </totalAmount>

            <!-- ─── TIMESTAMPS ────────────────────────────────────────────── -->

            <!--
              ISO-8601 COMBINED DATETIME PATTERN
              ────────────────────────────────────
              Use when date and time are stored in separate JSON fields.
            -->
            <sourceSystemCreatedAt>
              <xsl:value-of select="$scheduledIso"/>
              <!--
                NOTE: $scheduledIso is built from /root/scheduleDate and /root/scheduleTime.
                TODO: Adjust the global variables at the top of this file to match
                      your actual date/time field names.
              -->
            </sourceSystemCreatedAt>

            <!-- ─── NESTED COLLECTIONS ────────────────────────────────────── -->

            <!--
              NESTED LOOP PATTERN
              ────────────────────
              Use a nested xsl:for-each when a record contains a sub-array.
              Example: each reservation has multiple room nights.
            -->
            <roomNights>
              <xsl:for-each select="roomNights/roomNight">
                <!-- TODO: Replace path with your sub-array field name -->
                <roomNight>
                  <date><xsl:value-of select="normalize-space(date)"/></date>
                  <roomRate><xsl:value-of select="normalize-space(roomRate)"/></roomRate>
                </roomNight>
              </xsl:for-each>
            </roomNights>

            <!-- ─── STATIC / CONSTANT VALUES ──────────────────────────────── -->

            <!--
              STATIC VALUE PATTERN
              ─────────────────────
              Use xsl:text to output a fixed constant string.
            -->
            <sourceSystem>
              <xsl:text>PMS</xsl:text>
            </sourceSystem>

          </reservation>
        </xsl:for-each>
      </reservations>

    </canonical>

  </xsl:template>

  <!-- ══════════════════════════════════════════════════════════════════════
       NAMED TEMPLATE — REUSABLE HELPER
       ─────────────────────────────────────────────────────────────────────
       Named templates work like functions; call them with:
         <xsl:call-template name="formatDate">
           <xsl:with-param name="rawDate" select="someField"/>
         </xsl:call-template>
       ══════════════════════════════════════════════════════════════════════ -->
  <xsl:template name="formatDate">
    <xsl:param name="rawDate"/>
    <!--
      If rawDate contains a time part (e.g. "2026-06-10T14:00:00Z"),
      strip it and return only the date "2026-06-10".
    -->
    <xsl:choose>
      <xsl:when test="contains($rawDate, 'T')">
        <xsl:value-of select="substring-before($rawDate, 'T')"/>
      </xsl:when>
      <xsl:otherwise>
        <xsl:value-of select="normalize-space($rawDate)"/>
      </xsl:otherwise>
    </xsl:choose>
  </xsl:template>

</xsl:stylesheet>
""";
    }
}

