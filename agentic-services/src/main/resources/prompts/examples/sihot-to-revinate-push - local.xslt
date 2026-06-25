<?xml version="1.0" encoding="UTF-8"?>
<xsl:transform
  xmlns:xsl="http://www.w3.org/1999/XSL/Transform"
  xmlns:xs="http://www.w3.org/2001/XMLSchema"
  xmlns:fn="http://www.w3.org/2005/xpath-functions"
  xmlns:exsl="http://exslt.org/common"
  xmlns:fcn="http://www.revinate.com/2018/local-functions"
  xmlns:jolt="http://revinate.com/xslt/functions"
  exclude-result-prefixes="xs fn fcn exsl" version="3.0">
    <xsl:output indent="yes" method="text"/>
    <!-- Initialize parameters -->
    <xsl:param name="payload"/>
    <xsl:param name="payloadFile"/>
    <xsl:param name="cdata"/>
    <!-- Connection data variables - Dynamic values enabled 
    <xsl:variable name="timeZone">
        <xsl:value-of select="jolt:cdata($cdata, '$.timeZone')"/>
    </xsl:variable>
    <xsl:variable name="connectionAccountId">
        <xsl:value-of select="jolt:cdata($cdata, '$.accountId')"/>
    </xsl:variable>
    <xsl:variable name="connectionRemoteSystemType">
        <xsl:value-of select="jolt:cdata($cdata, '$.remoteSystemType')"/>
    </xsl:variable>
    <xsl:variable name="remoteSystemVendor">
        <xsl:value-of select="jolt:cdata($cdata, '$.remoteSystemVendor')"/>
    </xsl:variable>
    <xsl:variable name="remoteSystemProduct">
        <xsl:value-of select="jolt:cdata($cdata, '$.remoteSystemProduct')"/>
    </xsl:variable>
    <xsl:variable name="connectionRemoteSystemVersionNumber">
        <xsl:value-of select="jolt:cdata($cdata, '$.remoteSystemSystemVersionNumber')"/>
    </xsl:variable>
	-->
	<!-- Connection data variables - Hardcoded values commented out   --> 
       <xsl:variable name="timeZone">
			<xsl:value-of select="'UTC'"/>
	   </xsl:variable>
	   <xsl:variable name="connectionAccountId">
			<xsl:value-of select="'SIHOT'"/>
	   </xsl:variable>
	   <xsl:variable name="connectionRemoteSystemType">
			<xsl:value-of select="'SIHOT'"/>
	   </xsl:variable>
	   <xsl:variable name="remoteSystemVendor">
			<xsl:value-of select="'SIHOT-PUSH'"/>
	   </xsl:variable>
	   <xsl:variable name="remoteSystemProduct">
			<xsl:value-of select="'SIHOT-PUSH-PMS'"/>
	   </xsl:variable>
			<xsl:variable name="connectionRemoteSystemVersionNumber">
	   <xsl:value-of select="'737373'"/></xsl:variable>

    <xsl:template name="message-type">V1_ROOM_RESERVATION_EVENT</xsl:template>
    <!-- Convert JSON to XML - Support both direct payload and file input -->
    <xsl:variable name="jsonContent" select="if ($payloadFile != '') then unparsed-text($payloadFile) else $payload"/>
    <xsl:variable name="resultXML" select="json-to-xml($jsonContent)"/>
    <!-- Main template -->
    <xsl:template match="/" name="xsl:initial-template">
        <xsl:variable name="transformedXml">
            <array xmlns="http://www.w3.org/2005/xpath-functions">
                <!-- Handle SIHOT AUTOTASK/RESERVATION structure -->
                <xsl:for-each select="$resultXML/fn:map/fn:map[@key='AUTOTASK']/fn:map[@key='RESERVATION']">
                    <xsl:call-template name="reservationMessage">
                        <xsl:with-param name="reservationData" select="."/>
                    </xsl:call-template>
                </xsl:for-each>
            </array>
        </xsl:variable>
        <xsl:variable name="jsonOutput" select="xml-to-json($transformedXml, map {'indent': true()})"/>
        <!-- Post-process to replace scientific notation with decimal notation -->
        <xsl:variable name="step1" select="replace($jsonOutput, '(\d)\.(\d)E8', '$1$20000000')"/>
        <xsl:variable name="step2" select="replace($step1, '(\d)\.(\d)(\d)E8', '$1$2$3000000')"/>
        <xsl:variable name="step3" select="replace($step2, '(\d)E8', '$100000000')"/>
        <xsl:variable name="step4" select="replace($step3, '(\d)\.(\d)E7', '$1$2000000')"/>
        <xsl:variable name="step5" select="replace($step4, '(\d)\.(\d)(\d)E7', '$1$2$3000000')"/>
        <xsl:variable name="step6" select="replace($step5, '(\d)E7', '$10000000')"/>
        <xsl:variable name="step7" select="replace($step6, '(\d)\.(\d)E9', '$1$200000000')"/>
        <xsl:variable name="step8" select="replace($step7, '(\d)\.(\d)(\d)E9', '$1$2$30000000')"/>
        <xsl:variable name="step9" select="replace($step8, '(\d)E9', '$1000000000')"/>
        <xsl:value-of select="$step9"/>
    </xsl:template>
    <!-- Reservation message template -->
    <xsl:template name="reservationMessage">
        <xsl:param name="reservationData" select="."/>
        <map xmlns="http://www.w3.org/2005/xpath-functions">
            <map key="roomReservationUpdatedEvent" xmlns="http://www.w3.org/2005/xpath-functions">
                <map key="roomReservation" xmlns="http://www.w3.org/2005/xpath-functions">
                    <!-- Reservation ID -->
                    <xsl:call-template name="generateId">
                        <xsl:with-param name="objectName" select="'id'"/>
                        <xsl:with-param name="accountId" select="$connectionAccountId"/>
                        <xsl:with-param name="sourceSystemRoomReservationId" select="concat($reservationData/fn:number[@key='resno'], '-', $reservationData/fn:number[@key='subno'])"/>
                        <xsl:with-param name="sourceSystemId" select="$connectionRemoteSystemVersionNumber"/>
                    </xsl:call-template>
                    <!-- Source System Information -->
                    <xsl:call-template name="generateSourceSystemType">
                        <xsl:with-param name="sourceSystemType" select="'ROOM_RESERVATION_SOURCE_SYSTEM_TYPE_PROPERTY_MANAGEMENT_SYSTEM'"/>
                    </xsl:call-template>
                    <xsl:call-template name="generateSourceSystemVendor">
                        <xsl:with-param name="sourceSystemVendor" select="$remoteSystemVendor"/>
                    </xsl:call-template>
                    <xsl:call-template name="generateSourceSystemProduct">
                        <xsl:with-param name="sourceSystemProduct" select="$remoteSystemProduct"/>
                    </xsl:call-template>
                    <!-- Last Modified Information -->
                    <xsl:call-template name="generateSourceSystemLastModifiedAt">
                        <xsl:with-param name="sourceSystemLastModifiedAt" select="$reservationData/fn:string[@key='salesdate']"/>
                    </xsl:call-template>
                    <!-- Reservation Status -->
                    <xsl:variable name="reservationStatus">
                        <xsl:choose>
                            <xsl:when test="$reservationData/fn:string[@key='cancellationdate'] != '' and $reservationData/fn:string[@key='cancellationdate'] != '2026-05-14'">
                                <xsl:value-of select="'ROOM_RESERVATION_STATUS_CODE_CANCELED'"/>
                            </xsl:when>
                            <xsl:when test="$reservationData/fn:string[@key='restype'] = 'G'">
                                <xsl:value-of select="'ROOM_RESERVATION_STATUS_CODE_CHECKED_OUT'"/>
                            </xsl:when>
                            <xsl:when test="$reservationData/fn:string[@key='restype'] = 'I'">
                                <xsl:value-of select="'ROOM_RESERVATION_STATUS_CODE_IN_HOUSE'"/>
                            </xsl:when>
                            <xsl:otherwise>
                                <xsl:value-of select="'ROOM_RESERVATION_STATUS_CODE_RESERVED'"/>
                            </xsl:otherwise>
                        </xsl:choose>
                    </xsl:variable>
                    <xsl:call-template name="generateStatusCode">
                        <xsl:with-param name="statusCode" select="$reservationStatus"/>
                    </xsl:call-template>
                    <!-- Confirmation Code -->
                    <xsl:call-template name="generateConfirmationCode">
                        <xsl:with-param name="confirmationCode" select="concat($reservationData/fn:number[@key='resno'], '-', $reservationData/fn:number[@key='subno'])"/>
                    </xsl:call-template>
                    <!-- Booking Information -->
                    <xsl:call-template name="generateBookedAt">
                        <xsl:with-param name="bookedAt" select="$reservationData/fn:string[@key='salesdate']"/>
                    </xsl:call-template>
                    <!-- Market and Source -->
                    <xsl:call-template name="generateReservationSource">
                        <xsl:with-param name="reservationSource" select="$reservationData/fn:string[@key='channel']"/>
                    </xsl:call-template>
                    <!-- Guarantee Code -->
                    <xsl:call-template name="generateGuaranteeCode">
                        <xsl:with-param name="guaranteeCode" select="$reservationData/fn:string[@key='discountgroup']"/>
                    </xsl:call-template>
                    <!-- RequestedBy Profile - Mapped from ORDERER -->
                    <map key="requestedBy" xmlns="http://www.w3.org/2005/xpath-functions">
                        <map key="id" xmlns="http://www.w3.org/2005/xpath-functions">
                            <string key="accountId" xmlns="http://www.w3.org/2005/xpath-functions">
                                <xsl:value-of select="$connectionAccountId"/>
                            </string>
                            <string key="sourceSystemProfileId" xmlns="http://www.w3.org/2005/xpath-functions">
                                <xsl:value-of select="if ($reservationData/fn:map[@key='ORDERER']/fn:number[@key='ORDERER-OBJID']) then string($reservationData/fn:map[@key='ORDERER']/fn:number[@key='ORDERER-OBJID']) else ''"/>
                            </string>
                            <number key="sourceSystemId" xmlns="http://www.w3.org/2005/xpath-functions">
                                <xsl:choose>
                                    <xsl:when test="$connectionRemoteSystemVersionNumber != ''">
                                        <xsl:value-of select="number($connectionRemoteSystemVersionNumber)"/>
                                    </xsl:when>
                                    <xsl:otherwise>0</xsl:otherwise>
                                </xsl:choose>
                            </number>
                        </map>
                        <!-- Name fields from ORDERER -->
                        <xsl:if test="$reservationData/fn:map[@key='ORDERER']/fn:string[@key='name1']">
                            <string key="firstName" xmlns="http://www.w3.org/2005/xpath-functions">
                                <xsl:value-of select="$reservationData/fn:map[@key='ORDERER']/fn:string[@key='name1']"/>
                            </string>
                        </xsl:if>
                        <xsl:if test="$reservationData/fn:map[@key='ORDERER']/fn:string[@key='name2'] != ''">
                            <string key="lastName" xmlns="http://www.w3.org/2005/xpath-functions">
                                <xsl:value-of select="$reservationData/fn:map[@key='ORDERER']/fn:string[@key='name2']"/>
                            </string>
                        </xsl:if>
                        <!-- External IDs -->
                        <array key="externalIds" xmlns="http://www.w3.org/2005/xpath-functions"/>
                        <array key="tags" xmlns="http://www.w3.org/2005/xpath-functions"/>
                        <!-- Phone Numbers from ORDERER -->
                        <array key="phoneNumbers" xmlns="http://www.w3.org/2005/xpath-functions">
                            <xsl:if test="$reservationData/fn:map[@key='ORDERER']/fn:string[@key='phone'] != ''">
                                <map xmlns="http://www.w3.org/2005/xpath-functions">
                                    <map key="phoneNumber" xmlns="http://www.w3.org/2005/xpath-functions">
                                        <map key="id" xmlns="http://www.w3.org/2005/xpath-functions">
                                            <string key="phoneNumber" xmlns="http://www.w3.org/2005/xpath-functions">
                                                <xsl:value-of select="$reservationData/fn:map[@key='ORDERER']/fn:string[@key='phone']"/>
                                            </string>
                                        </map>
                                    </map>
                                    <boolean key="isPrimary" xmlns="http://www.w3.org/2005/xpath-functions">true</boolean>
                                    <string key="phoneNumberTechnologyTypeStrict" xmlns="http://www.w3.org/2005/xpath-functions">PROFILE_PHONE_NUMBER_TECHNOLOGY_TYPE_VOICE</string>
                                    <string key="phoneNumberLocationTypeStrict" xmlns="http://www.w3.org/2005/xpath-functions">PROFILE_PHONE_NUMBER_LOCATION_TYPE_HOME</string>
                                </map>
                            </xsl:if>
                            <xsl:if test="$reservationData/fn:map[@key='ORDERER']/fn:string[@key='mobile1'] != ''">
                                <map xmlns="http://www.w3.org/2005/xpath-functions">
                                    <map key="phoneNumber" xmlns="http://www.w3.org/2005/xpath-functions">
                                        <map key="id" xmlns="http://www.w3.org/2005/xpath-functions">
                                            <string key="phoneNumber" xmlns="http://www.w3.org/2005/xpath-functions">
                                                <xsl:value-of select="$reservationData/fn:map[@key='ORDERER']/fn:string[@key='mobile1']"/>
                                            </string>
                                        </map>
                                    </map>
                                    <boolean key="isPrimary" xmlns="http://www.w3.org/2005/xpath-functions">false</boolean>
                                    <string key="phoneNumberTechnologyTypeStrict" xmlns="http://www.w3.org/2005/xpath-functions">PROFILE_PHONE_NUMBER_TECHNOLOGY_TYPE_VOICE</string>
                                    <string key="phoneNumberLocationTypeStrict" xmlns="http://www.w3.org/2005/xpath-functions">PROFILE_PHONE_NUMBER_LOCATION_TYPE_MOBILE</string>
                                </map>
                            </xsl:if>
                        </array>
                        <!-- Email Addresses from ORDERER -->
                        <array key="emailAddresses" xmlns="http://www.w3.org/2005/xpath-functions">
                            <xsl:if test="$reservationData/fn:map[@key='ORDERER']/fn:string[@key='email1'] != ''">
                                <map xmlns="http://www.w3.org/2005/xpath-functions">
                                    <map key="emailAddress" xmlns="http://www.w3.org/2005/xpath-functions">
                                        <map key="id" xmlns="http://www.w3.org/2005/xpath-functions">
                                            <string key="emailAddress" xmlns="http://www.w3.org/2005/xpath-functions">
                                                <xsl:value-of select="$reservationData/fn:map[@key='ORDERER']/fn:string[@key='email1']"/>
                                            </string>
                                        </map>
                                    </map>
                                    <boolean key="isPrimary" xmlns="http://www.w3.org/2005/xpath-functions">true</boolean>
                                    <string key="emailAddressTypeStrict" xmlns="http://www.w3.org/2005/xpath-functions">PROFILE_EMAIL_ADDRESS_TYPE_PERSONAL</string>
                                </map>
                            </xsl:if>
                        </array>
                        <!-- Postal Addresses from ORDERER -->
                        <array key="postalAddresses" xmlns="http://www.w3.org/2005/xpath-functions">
                            <xsl:if test="$reservationData/fn:map[@key='ORDERER']/fn:string[@key='street'] != '' or $reservationData/fn:map[@key='ORDERER']/fn:string[@key='city'] != '' or $reservationData/fn:map[@key='ORDERER']/fn:string[@key='postcode'] != ''">
                                <map xmlns="http://www.w3.org/2005/xpath-functions">
                                    <map key="postalAddress" xmlns="http://www.w3.org/2005/xpath-functions">
                                        <xsl:if test="$reservationData/fn:map[@key='ORDERER']/fn:string[@key='city'] != ''">
                                            <string key="locality" xmlns="http://www.w3.org/2005/xpath-functions">
                                                <xsl:value-of select="$reservationData/fn:map[@key='ORDERER']/fn:string[@key='city']"/>
                                            </string>
                                        </xsl:if>
                                        <xsl:if test="$reservationData/fn:map[@key='ORDERER']/fn:string[@key='postcode'] != ''">
                                            <string key="postalCode" xmlns="http://www.w3.org/2005/xpath-functions">
                                                <xsl:value-of select="$reservationData/fn:map[@key='ORDERER']/fn:string[@key='postcode']"/>
                                            </string>
                                        </xsl:if>
                                        <xsl:if test="$reservationData/fn:map[@key='ORDERER']/fn:string[@key='country'] != ''">
                                            <string key="country" xmlns="http://www.w3.org/2005/xpath-functions">
                                                <xsl:value-of select="$reservationData/fn:map[@key='ORDERER']/fn:string[@key='country']"/>
                                            </string>
                                        </xsl:if>
                                    </map>
                                    <boolean key="isPrimary" xmlns="http://www.w3.org/2005/xpath-functions">true</boolean>
                                </map>
                            </xsl:if>
                        </array>
                        <!-- Social Media Accounts -->
                        <array key="socialMediaAccounts" xmlns="http://www.w3.org/2005/xpath-functions">
                            <xsl:for-each select="$reservationData/fn:map[@key='ORDERER']/fn:map[@key='SOCIALMEDIA']/fn:map[@key='SOCIALMEDIAACCOUNT']">
                                <map xmlns="http://www.w3.org/2005/xpath-functions">
                                    <string key="platform" xmlns="http://www.w3.org/2005/xpath-functions">
                                        <xsl:value-of select="fn:string[@key='platform']"/>
                                    </string>
                                    <string key="handle" xmlns="http://www.w3.org/2005/xpath-functions">
                                        <xsl:value-of select="fn:string[@key='handle']"/>
                                    </string>
                                    <string key="url" xmlns="http://www.w3.org/2005/xpath-functions">
                                        <xsl:value-of select="fn:string[@key='url']"/>
                                    </string>
                                </map>
                            </xsl:for-each>
                        </array>
                        <!-- Anniversaries -->
                        <array key="anniversaries" xmlns="http://www.w3.org/2005/xpath-functions">
                            <xsl:for-each select="$reservationData/fn:map[@key='ORDERER']/fn:map[@key='ANNIVERSARIES']/fn:map[@key='ANNIVERSARY']">
                                <map xmlns="http://www.w3.org/2005/xpath-functions">
                                    <string key="type" xmlns="http://www.w3.org/2005/xpath-functions">
                                        <xsl:value-of select="fn:string[@key='type']"/>
                                    </string>
                                    <string key="eventDate" xmlns="http://www.w3.org/2005/xpath-functions">
                                        <xsl:value-of select="fn:string[@key='date']"/>
                                    </string>
                                    <string key="description" xmlns="http://www.w3.org/2005/xpath-functions">
                                        <xsl:value-of select="fn:string[@key='description']"/>
                                    </string>
                                </map>
                            </xsl:for-each>
                        </array>
                        <!-- Memberships - Loyalty Cards - empty array as per sample -->
                        <array key="memberships" xmlns="http://www.w3.org/2005/xpath-functions"/>
                        <!-- Notes -->
                        <array key="notes" xmlns="http://www.w3.org/2005/xpath-functions"/>
                        <!-- User Defined Fields -->
                        <array key="userDefinedFields" xmlns="http://www.w3.org/2005/xpath-functions">
                            <xsl:for-each select="$reservationData/fn:map[@key='ORDERER']/fn:map[@key='USERDEFINEDFIELDS']/fn:map[@key='USERDEFINEDFIELD']">
                                <map xmlns="http://www.w3.org/2005/xpath-functions">
                                    <string key="name" xmlns="http://www.w3.org/2005/xpath-functions">
                                        <xsl:value-of select="fn:string[@key='name']"/>
                                    </string>
                                    <xsl:choose>
                                        <xsl:when test="fn:string[@key='type'] = 'STRING'">
                                            <string key="valueString" xmlns="http://www.w3.org/2005/xpath-functions">
                                                <xsl:value-of select="fn:string[@key='value']"/>
                                            </string>
                                        </xsl:when>
                                        <xsl:when test="fn:string[@key='type'] = 'BOOL'">
                                            <boolean key="valueBool" xmlns="http://www.w3.org/2005/xpath-functions">
                                                <xsl:value-of select="fn:string[@key='value'] = 'true'"/>
                                            </boolean>
                                        </xsl:when>
                                        <xsl:when test="fn:string[@key='type'] = 'DATE'">
                                            <string key="valueDate" xmlns="http://www.w3.org/2005/xpath-functions">
                                                <xsl:value-of select="fn:string[@key='value']"/>
                                            </string>
                                        </xsl:when>
                                        <xsl:when test="fn:string[@key='type'] = 'TIMESTAMP'">
                                            <string key="valueTimestamp" xmlns="http://www.w3.org/2005/xpath-functions">
                                                <xsl:value-of select="fn:string[@key='value']"/>
                                            </string>
                                        </xsl:when>
                                    </xsl:choose>
                                </map>
                            </xsl:for-each>
                        </array>
                    </map>
                    <!-- External IDs -->
                    <array key="externalIds" xmlns="http://www.w3.org/2005/xpath-functions">
                        <!-- Map GDS reservation number -->
                        <xsl:if test="$reservationData/fn:string[@key='gdsresnumber'] != ''">
                            <map xmlns="http://www.w3.org/2005/xpath-functions">
                                <string key="externalId" xmlns="http://www.w3.org/2005/xpath-functions">
                                    <xsl:value-of select="$reservationData/fn:string[@key='gdsresnumber']"/>
                                </string>
                                <string key="externalIdType" xmlns="http://www.w3.org/2005/xpath-functions">EXTERNAL_ID_TYPE_OTHER</string>
                                <string key="externalSystemType" xmlns="http://www.w3.org/2005/xpath-functions">EXTERNAL_SYSTEM_TYPE_GLOBAL_DISTRIBUTION_SYSTEM</string>
                                <string key="externalSystemProduct" xmlns="http://www.w3.org/2005/xpath-functions">GDS</string>
                                <boolean key="isGuestFacing" xmlns="http://www.w3.org/2005/xpath-functions">true</boolean>
                            </map>
                        </xsl:if>
                        <!-- Map external reference -->
                        <xsl:if test="$reservationData/fn:string[@key='externalreference'] != ''">
                            <map xmlns="http://www.w3.org/2005/xpath-functions">
                                <string key="externalId" xmlns="http://www.w3.org/2005/xpath-functions">
                                    <xsl:value-of select="$reservationData/fn:string[@key='externalreference']"/>
                                </string>
                                <string key="externalIdType" xmlns="http://www.w3.org/2005/xpath-functions">EXTERNAL_ID_TYPE_OTHER</string>
                                <string key="externalSystemType" xmlns="http://www.w3.org/2005/xpath-functions">EXTERNAL_SYSTEM_TYPE_CENTRAL_RESERVATION_SYSTEM</string>
                                <string key="externalSystemProduct" xmlns="http://www.w3.org/2005/xpath-functions">
                                    <xsl:value-of select="$reservationData/fn:string[@key='channel']"/>
                                </string>
                                <boolean key="isGuestFacing" xmlns="http://www.w3.org/2005/xpath-functions">true</boolean>
                            </map>
                        </xsl:if>
                        <!-- Map EXTERNALIDS array -->
                        <xsl:for-each select="$reservationData/fn:map[@key='EXTERNALIDS']/fn:map[@key='EXTERNALID']">
                            <xsl:if test="fn:string[@key='externalid'] != ''">
                                <map xmlns="http://www.w3.org/2005/xpath-functions">
                                    <string key="externalId" xmlns="http://www.w3.org/2005/xpath-functions">
                                        <xsl:value-of select="fn:string[@key='externalid']"/>
                                    </string>
                                    <string key="externalIdType" xmlns="http://www.w3.org/2005/xpath-functions">EXTERNAL_ID_TYPE_OTHER</string>
                                    <string key="externalSystemType" xmlns="http://www.w3.org/2005/xpath-functions">EXTERNAL_SYSTEM_TYPE_PROPERTY_MANAGEMENT_SYSTEM</string>
                                    <string key="externalSystemProduct" xmlns="http://www.w3.org/2005/xpath-functions">
                                        <xsl:value-of select="fn:string[@key='externaltype']"/>
                                    </string>
                                    <boolean key="isGuestFacing" xmlns="http://www.w3.org/2005/xpath-functions">false</boolean>
                                </map>
                            </xsl:if>
                        </xsl:for-each>
                    </array>
                    <!-- Room Stays -->
                    <array key="roomStays" xmlns="http://www.w3.org/2005/xpath-functions">
                        <xsl:for-each select="$reservationData/fn:map[@key='ROOMS']/fn:map[@key='ROOM']">
                            <map xmlns="http://www.w3.org/2005/xpath-functions">
                                <!-- Room Stay ID -->
                                <xsl:call-template name="generateRoomStayId">
                                    <xsl:with-param name="objectName" select="'id'"/>
                                    <xsl:with-param name="accountId" select="$connectionAccountId"/>
                                    <xsl:with-param name="sourceSystemRoomReservationId" select="concat($reservationData/fn:number[@key='resno'], '-', $reservationData/fn:number[@key='subno'])"/>
                                    <xsl:with-param name="sourceSystemId" select="$connectionRemoteSystemVersionNumber"/>
                                    <xsl:with-param name="roomingListID" select="fn:number[@key='ROOMINGLIST-OBJID']"/>
                                </xsl:call-template>
                                <!-- Status Code -->
                                <xsl:call-template name="generateStatusCode">
                                    <xsl:with-param name="statusCode" select="$reservationStatus"/>
                                </xsl:call-template>
                                <!-- Check-in Date -->
                                <xsl:if test="fn:string[@key='checkindate']">
                                    <xsl:call-template name="generateDate">
                                        <xsl:with-param name="objectName" select="'checkInDate'"/>
                                        <xsl:with-param name="dateValue" select="fn:string[@key='checkindate']"/>
                                    </xsl:call-template>
                                </xsl:if>
                                <!-- Check-out Date -->
                                <xsl:if test="fn:string[@key='dateto']">
                                    <xsl:call-template name="generateDate">
                                        <xsl:with-param name="objectName" select="'checkOutDate'"/>
                                        <xsl:with-param name="dateValue" select="fn:string[@key='dateto']"/>
                                    </xsl:call-template>
                                </xsl:if>
                                <!-- Number of Adults/Children/Infants/Teenagers -->
                                <xsl:call-template name="generateNumberOfAdults">
                                    <xsl:with-param name="numberOfAdults" select="if (fn:number[@key='noofadults']) then fn:number[@key='noofadults'] else 0"/>
                                </xsl:call-template>
                                <xsl:call-template name="generateNumberOfChildren">
                                    <xsl:with-param name="numberOfChildren" select="if (fn:number[@key='noofchildren']) then fn:number[@key='noofchildren'] else 0"/>
                                </xsl:call-template>
                                <xsl:call-template name="generateNumberOfInfants">
                                    <xsl:with-param name="numberOfInfants" select="0"/>
                                </xsl:call-template>
                                <xsl:call-template name="generateNumberOfTeenagers">
                                    <xsl:with-param name="numberOfTeenagers" select="if (fn:number[@key='noofteenagers']) then fn:number[@key='noofteenagers'] else 0"/>
                                </xsl:call-template>
                                <!-- Room Type -->
                                <xsl:call-template name="generateRoomType">
                                    <xsl:with-param name="roomType" select="fn:string[@key='category']"/>
                                </xsl:call-template>
                                <!-- Room Type Charge Code -->
                                <xsl:call-template name="generateRoomTypeChargeCode">
                                    <xsl:with-param name="roomTypeChargeCode" select="fn:string[@key='category']"/>
                                </xsl:call-template>
                                <!-- Rate Information - Use forecast rate data -->
                                <xsl:variable name="rateAmount" select="if ($reservationData/fn:number[@key='forecastrategross']) then $reservationData/fn:number[@key='forecastrategross'] else 0"/>
                                <xsl:variable name="sourceCurrency" select="if ($reservationData/fn:string[@key='currency']) then $reservationData/fn:string[@key='currency'] else 'USD'"/>
                                <xsl:call-template name="generateRevenueObject">
                                    <xsl:with-param name="objectName" select="'revenueFromRateBeforeTaxes'"/>
                                    <xsl:with-param name="originalUnits" select="floor($rateAmount)"/>
                                    <xsl:with-param name="originalNanos" select="$rateAmount"/>
                                    <xsl:with-param name="originalCurrency" select="$sourceCurrency"/>
                                </xsl:call-template>
                                <xsl:call-template name="generateRevenueObject">
                                    <xsl:with-param name="objectName" select="'revenueFromRateAfterTaxes'"/>
                                    <xsl:with-param name="originalUnits" select="floor($rateAmount)"/>
                                    <xsl:with-param name="originalNanos" select="$rateAmount"/>
                                    <xsl:with-param name="originalCurrency" select="$sourceCurrency"/>
                                </xsl:call-template>
                                <!-- Guests -->
                                <array key="guests" xmlns="http://www.w3.org/2005/xpath-functions">
                                    <xsl:for-each select="fn:map[@key='PERSON']">
                                        <map xmlns="http://www.w3.org/2005/xpath-functions">
                                            <!-- Guest ID structure -->
                                            <map key="id" xmlns="http://www.w3.org/2005/xpath-functions">
                                                <string key="accountId" xmlns="http://www.w3.org/2005/xpath-functions">
                                                    <xsl:value-of select="$connectionAccountId"/>
                                                </string>
                                                <string key="sourceSystemProfileId" xmlns="http://www.w3.org/2005/xpath-functions">
                                                    <xsl:value-of select="if (fn:number[@key='PERSON-OBJID']) then string(fn:number[@key='PERSON-OBJID']) else '0'"/>
                                                </string>
                                                <number key="sourceSystemId" xmlns="http://www.w3.org/2005/xpath-functions">
                                                    <xsl:choose>
                                                        <xsl:when test="$connectionRemoteSystemVersionNumber != ''">
                                                            <xsl:value-of select="number($connectionRemoteSystemVersionNumber)"/>
                                                        </xsl:when>
                                                        <xsl:otherwise>0</xsl:otherwise>
                                                    </xsl:choose>
                                                </number>
                                            </map>
                                            <!-- Profile Type -->
                                            <string key="profileType" xmlns="http://www.w3.org/2005/xpath-functions">PROFILE_TYPE_CUSTOMER</string>
                                            <!-- Source System Type -->
                                            <string key="sourceSystemType" xmlns="http://www.w3.org/2005/xpath-functions">PROFILE_SOURCE_SYSTEM_TYPE_PROPERTY_MANAGEMENT_SYSTEM</string>
                                            <!-- Source System Fields -->
                                            <string key="sourceSystemVendor" xmlns="http://www.w3.org/2005/xpath-functions">
                                                <xsl:value-of select="$remoteSystemVendor"/>
                                            </string>
                                            <string key="sourceSystemProduct" xmlns="http://www.w3.org/2005/xpath-functions">
                                                <xsl:value-of select="$remoteSystemProduct"/>
                                            </string>
                                            <string key="sourceSystemCreatedBy" xmlns="http://www.w3.org/2005/xpath-functions">SYSTEM</string>
                                            <string key="sourceSystemCreatedAt" xmlns="http://www.w3.org/2005/xpath-functions">
                                                <xsl:value-of select="current-dateTime()"/>
                                            </string>
                                            <!-- Name Fields -->
                                            <xsl:if test="fn:string[@key='name1']">
                                                <string key="firstName" xmlns="http://www.w3.org/2005/xpath-functions">
                                                    <xsl:value-of select="fn:string[@key='name1']"/>
                                                </string>
                                            </xsl:if>
                                            <xsl:if test="fn:string[@key='name2'] != ''">
                                                <string key="lastName" xmlns="http://www.w3.org/2005/xpath-functions">
                                                    <xsl:value-of select="fn:string[@key='name2']"/>
                                                </string>
                                            </xsl:if>
                                            <xsl:if test="fn:string[@key='title']">
                                                <string key="namePrefix" xmlns="http://www.w3.org/2005/xpath-functions">
                                                    <xsl:value-of select="fn:string[@key='title']"/>
                                                </string>
                                            </xsl:if>
                                            <xsl:if test="fn:string[@key='salutation']">
                                                <string key="nameSuffix" xmlns="http://www.w3.org/2005/xpath-functions">
                                                    <xsl:value-of select="fn:string[@key='salutation']"/>
                                                </string>
                                            </xsl:if>
                                            <!-- Date of Birth -->
                                            <xsl:if test="fn:string[@key='birthdate']">
                                                <xsl:variable name="birthDate" select="fn:string[@key='birthdate']"/>
                                                <xsl:if test="$birthDate != '' and string-length($birthDate) >= 10">
                                                    <number key="dateOfBirthDay" xmlns="http://www.w3.org/2005/xpath-functions">
                                                        <xsl:value-of select="number(substring($birthDate, 9, 2))"/>
                                                    </number>
                                                    <number key="dateOfBirthMonth" xmlns="http://www.w3.org/2005/xpath-functions">
                                                        <xsl:value-of select="number(substring($birthDate, 6, 2))"/>
                                                    </number>
                                                    <number key="dateOfBirthYear" xmlns="http://www.w3.org/2005/xpath-functions">
                                                        <xsl:value-of select="number(substring($birthDate, 1, 4))"/>
                                                    </number>
                                                </xsl:if>
                                            </xsl:if>
                                            <!-- Gender Field -->
                                            <string key="gender" xmlns="http://www.w3.org/2005/xpath-functions">
                                                <xsl:choose>
                                                    <xsl:when test="fn:string[@key='sex'] = 'M'">PROFILE_GENDER_MALE</xsl:when>
                                                    <xsl:when test="fn:string[@key='sex'] = 'F'">PROFILE_GENDER_FEMALE</xsl:when>
                                                    <xsl:otherwise>PROFILE_GENDER_UNSPECIFIED</xsl:otherwise>
                                                </xsl:choose>
                                            </string>
                                            <!-- Nationality Field -->
                                            <xsl:if test="fn:string[@key='country']">
                                                <string key="nationality" xmlns="http://www.w3.org/2005/xpath-functions">
                                                    <xsl:value-of select="fn:string[@key='country']"/>
                                                </string>
                                            </xsl:if>
                                            <!-- VIP Status -->
                                            <xsl:if test="fn:string[@key='vip'] != '' or fn:string[@key='vip2'] != ''">
                                                <string key="vipStatus" xmlns="http://www.w3.org/2005/xpath-functions">
                                                    <xsl:value-of select="if (fn:string[@key='vip'] != '') then fn:string[@key='vip'] else fn:string[@key='vip2']"/>
                                                </string>
                                            </xsl:if>
                                            <!-- Phone Numbers -->
                                            <array key="phoneNumbers" xmlns="http://www.w3.org/2005/xpath-functions">
                                                <xsl:if test="fn:map[@key='GUEST']/fn:string[@key='phone1'] != ''">
                                                    <map xmlns="http://www.w3.org/2005/xpath-functions">
                                                        <map key="phoneNumber" xmlns="http://www.w3.org/2005/xpath-functions">
                                                            <map key="id" xmlns="http://www.w3.org/2005/xpath-functions">
                                                                <string key="phoneNumber" xmlns="http://www.w3.org/2005/xpath-functions">
                                                                    <xsl:value-of select="fn:map[@key='GUEST']/fn:string[@key='phone1']"/>
                                                                </string>
                                                            </map>
                                                        </map>
                                                        <boolean key="isPrimary" xmlns="http://www.w3.org/2005/xpath-functions">true</boolean>
                                                        <string key="phoneNumberTechnologyTypeStrict" xmlns="http://www.w3.org/2005/xpath-functions">PROFILE_PHONE_NUMBER_TECHNOLOGY_TYPE_VOICE</string>
                                                        <string key="phoneNumberLocationTypeStrict" xmlns="http://www.w3.org/2005/xpath-functions">PROFILE_PHONE_NUMBER_LOCATION_TYPE_HOME</string>
                                                    </map>
                                                </xsl:if>
                                                <xsl:if test="fn:string[@key='mobile1'] != ''">
                                                    <map xmlns="http://www.w3.org/2005/xpath-functions">
                                                        <map key="phoneNumber" xmlns="http://www.w3.org/2005/xpath-functions">
                                                            <map key="id" xmlns="http://www.w3.org/2005/xpath-functions">
                                                                <string key="phoneNumber" xmlns="http://www.w3.org/2005/xpath-functions">
                                                                    <xsl:value-of select="fn:string[@key='mobile1']"/>
                                                                </string>
                                                            </map>
                                                        </map>
                                                        <boolean key="isPrimary" xmlns="http://www.w3.org/2005/xpath-functions">false</boolean>
                                                        <string key="phoneNumberTechnologyTypeStrict" xmlns="http://www.w3.org/2005/xpath-functions">PROFILE_PHONE_NUMBER_TECHNOLOGY_TYPE_VOICE</string>
                                                        <string key="phoneNumberLocationTypeStrict" xmlns="http://www.w3.org/2005/xpath-functions">PROFILE_PHONE_NUMBER_LOCATION_TYPE_MOBILE</string>
                                                    </map>
                                                </xsl:if>
                                            </array>
                                            <!-- Email Addresses -->
                                            <array key="emailAddresses" xmlns="http://www.w3.org/2005/xpath-functions">
                                                <xsl:if test="fn:string[@key='email1'] != ''">
                                                    <map xmlns="http://www.w3.org/2005/xpath-functions">
                                                        <map key="emailAddress" xmlns="http://www.w3.org/2005/xpath-functions">
                                                            <map key="id" xmlns="http://www.w3.org/2005/xpath-functions">
                                                                <string key="emailAddress" xmlns="http://www.w3.org/2005/xpath-functions">
                                                                    <xsl:value-of select="fn:string[@key='email1']"/>
                                                                </string>
                                                            </map>
                                                        </map>
                                                        <boolean key="isPrimary" xmlns="http://www.w3.org/2005/xpath-functions">true</boolean>
                                                        <string key="emailAddressTypeStrict" xmlns="http://www.w3.org/2005/xpath-functions">PROFILE_EMAIL_ADDRESS_TYPE_PERSONAL</string>
                                                    </map>
                                                </xsl:if>
                                            </array>
                                            <!-- Postal Addresses -->
                                            <array key="postalAddresses" xmlns="http://www.w3.org/2005/xpath-functions">
                                                <xsl:if test="fn:string[@key='street'] != '' or fn:string[@key='city'] != '' or fn:string[@key='postcode'] != ''">
                                                    <map xmlns="http://www.w3.org/2005/xpath-functions">
                                                        <map key="postalAddress" xmlns="http://www.w3.org/2005/xpath-functions">
                                                            <xsl:if test="fn:string[@key='city'] != ''">
                                                                <string key="locality" xmlns="http://www.w3.org/2005/xpath-functions">
                                                                    <xsl:value-of select="fn:string[@key='city']"/>
                                                                </string>
                                                            </xsl:if>
                                                            <xsl:if test="fn:string[@key='postcode'] != ''">
                                                                <string key="postalCode" xmlns="http://www.w3.org/2005/xpath-functions">
                                                                    <xsl:value-of select="fn:string[@key='postcode']"/>
                                                                </string>
                                                            </xsl:if>
                                                            <xsl:if test="fn:string[@key='country'] != ''">
                                                                <string key="country" xmlns="http://www.w3.org/2005/xpath-functions">
                                                                    <xsl:value-of select="fn:string[@key='country']"/>
                                                                </string>
                                                            </xsl:if>
                                                        </map>
                                                        <boolean key="isPrimary" xmlns="http://www.w3.org/2005/xpath-functions">true</boolean>
                                                    </map>
                                                </xsl:if>
                                            </array>
                                            <!-- External IDs - Guest IDs -->
                                            <array key="externalIds" xmlns="http://www.w3.org/2005/xpath-functions">
                                                <xsl:for-each select="fn:map[@key='GUEST-IDS']/fn:map[@key='GUEST-ID']">
                                                    <xsl:if test="fn:string[@key='number'] != ''">
                                                        <map xmlns="http://www.w3.org/2005/xpath-functions">
                                                            <string key="externalId" xmlns="http://www.w3.org/2005/xpath-functions">
                                                                <xsl:value-of select="fn:string[@key='number']"/>
                                                            </string>
                                                            <string key="externalIdType" xmlns="http://www.w3.org/2005/xpath-functions">EXTERNAL_ID_TYPE_OTHER</string>
                                                            <string key="externalSystemType" xmlns="http://www.w3.org/2005/xpath-functions">EXTERNAL_SYSTEM_TYPE_PROPERTY_MANAGEMENT_SYSTEM</string>
                                                            <string key="externalSystemProduct" xmlns="http://www.w3.org/2005/xpath-functions">
                                                                <xsl:value-of select="fn:string[@key='type']"/>
                                                            </string>
                                                            <boolean key="isGuestFacing" xmlns="http://www.w3.org/2005/xpath-functions">false</boolean>
                                                        </map>
                                                    </xsl:if>
                                                </xsl:for-each>
                                            </array>
                                            <!-- Memberships - Loyalty Cards - empty array as per sample -->
                                            <array key="memberships" xmlns="http://www.w3.org/2005/xpath-functions"/>
                                            <!-- Notes -->
                                            <array key="notes" xmlns="http://www.w3.org/2005/xpath-functions">
                                                <xsl:if test="fn:map[@key='COMMENTS']/fn:string[@key='general'] != ''">
                                                    <map xmlns="http://www.w3.org/2005/xpath-functions">
                                                        <string key="body" xmlns="http://www.w3.org/2005/xpath-functions">
                                                            <xsl:value-of select="fn:map[@key='COMMENTS']/fn:string[@key='general']"/>
                                                        </string>
                                                    </map>
                                                </xsl:if>
                                                <xsl:if test="fn:map[@key='GUEST']/fn:map[@key='COMMENTS']/fn:string[@key='general'] != ''">
                                                    <map xmlns="http://www.w3.org/2005/xpath-functions">
                                                        <string key="body" xmlns="http://www.w3.org/2005/xpath-functions">
                                                            <xsl:value-of select="fn:map[@key='GUEST']/fn:map[@key='COMMENTS']/fn:string[@key='general']"/>
                                                        </string>
                                                    </map>
                                                </xsl:if>
                                            </array>
                                            <!-- Tags -->
                                            <array key="tags" xmlns="http://www.w3.org/2005/xpath-functions">
                                                <xsl:for-each select="fn:map[@key='TAGS']/fn:array[@key='TAG']/fn:string">
                                                    <string xmlns="http://www.w3.org/2005/xpath-functions">
                                                        <xsl:value-of select="."/>
                                                    </string>
                                                </xsl:for-each>
                                            </array>
                                            <!-- Social Media Accounts -->
                                            <array key="socialMediaAccounts" xmlns="http://www.w3.org/2005/xpath-functions">
                                                <xsl:for-each select="fn:map[@key='GUEST']/fn:map[@key='SOCIALMEDIA']/fn:map[@key='SOCIALMEDIAACCOUNT']">
                                                    <map xmlns="http://www.w3.org/2005/xpath-functions">
                                                        <string key="platform" xmlns="http://www.w3.org/2005/xpath-functions">
                                                            <xsl:value-of select="fn:string[@key='platform']"/>
                                                        </string>
                                                        <string key="handle" xmlns="http://www.w3.org/2005/xpath-functions">
                                                            <xsl:value-of select="fn:string[@key='handle']"/>
                                                        </string>
                                                        <string key="url" xmlns="http://www.w3.org/2005/xpath-functions">
                                                            <xsl:value-of select="fn:string[@key='url']"/>
                                                        </string>
                                                    </map>
                                                </xsl:for-each>
                                            </array>
                                            <!-- Anniversaries -->
                                            <array key="anniversaries" xmlns="http://www.w3.org/2005/xpath-functions">
                                                <xsl:for-each select="fn:map[@key='GUEST']/fn:map[@key='ANNIVERSARIES']/fn:map[@key='ANNIVERSARY']">
                                                    <map xmlns="http://www.w3.org/2005/xpath-functions">
                                                        <string key="type" xmlns="http://www.w3.org/2005/xpath-functions">
                                                            <xsl:value-of select="fn:string[@key='type']"/>
                                                        </string>
                                                        <string key="eventDate" xmlns="http://www.w3.org/2005/xpath-functions">
                                                            <xsl:value-of select="fn:string[@key='date']"/>
                                                        </string>
                                                        <string key="description" xmlns="http://www.w3.org/2005/xpath-functions">
                                                            <xsl:value-of select="fn:string[@key='description']"/>
                                                        </string>
                                                    </map>
                                                </xsl:for-each>
                                            </array>
                                            <!-- User Defined Fields -->
                                            <array key="userDefinedFields" xmlns="http://www.w3.org/2005/xpath-functions">
                                                <xsl:for-each select="fn:map[@key='GUEST']/fn:map[@key='USERDEFINEDFIELDS']/fn:map[@key='USERDEFINEDFIELD']">
                                                    <map xmlns="http://www.w3.org/2005/xpath-functions">
                                                        <string key="name" xmlns="http://www.w3.org/2005/xpath-functions">
                                                            <xsl:value-of select="fn:string[@key='name']"/>
                                                        </string>
                                                        <xsl:choose>
                                                            <xsl:when test="fn:string[@key='type'] = 'STRING'">
                                                                <string key="valueString" xmlns="http://www.w3.org/2005/xpath-functions">
                                                                    <xsl:value-of select="fn:string[@key='value']"/>
                                                                </string>
                                                            </xsl:when>
                                                            <xsl:when test="fn:string[@key='type'] = 'BOOL'">
                                                                <boolean key="valueBool" xmlns="http://www.w3.org/2005/xpath-functions">
                                                                    <xsl:value-of select="fn:string[@key='value'] = 'true'"/>
                                                                </boolean>
                                                            </xsl:when>
                                                            <xsl:when test="fn:string[@key='type'] = 'DATE'">
                                                                <string key="valueDate" xmlns="http://www.w3.org/2005/xpath-functions">
                                                                    <xsl:value-of select="fn:string[@key='value']"/>
                                                                </string>
                                                            </xsl:when>
                                                            <xsl:when test="fn:string[@key='type'] = 'TIMESTAMP'">
                                                                <string key="valueTimestamp" xmlns="http://www.w3.org/2005/xpath-functions">
                                                                    <xsl:value-of select="fn:string[@key='value']"/>
                                                                </string>
                                                            </xsl:when>
                                                        </xsl:choose>
                                                    </map>
                                                </xsl:for-each>
                                            </array>
                                        </map>
                                    </xsl:for-each>
                                </array>
                                <!-- Rate Plans -->
                                <array key="ratePlans" xmlns="http://www.w3.org/2005/xpath-functions">
                                    <map xmlns="http://www.w3.org/2005/xpath-functions">
                                        <!-- Rate Code -->
                                        <xsl:if test="$reservationData/fn:string[@key='ratecategory']">
                                            <string key="rateCode" xmlns="http://www.w3.org/2005/xpath-functions">
                                                <xsl:value-of select="$reservationData/fn:string[@key='ratecategory']"/>
                                            </string>
                                        </xsl:if>
                                        <!-- Start At -->
                                        <xsl:if test="fn:string[@key='datefrom']">
                                            <string key="startAt" xmlns="http://www.w3.org/2005/xpath-functions">
                                                <xsl:variable name="dateStr" select="fn:string[@key='datefrom']"/>
                                                <xsl:value-of select="concat($dateStr, 'T00:00:00.000Z')"/>
                                            </string>
                                        </xsl:if>
                                        <!-- Duration Value -->
                                        <number key="durationValue" xmlns="http://www.w3.org/2005/xpath-functions">
                                            <xsl:value-of select="if (fn:number[@key='noofnights']) then fn:number[@key='noofnights'] else 1"/>
                                        </number>
                                        <!-- Duration Unit -->
                                        <string key="durationUnit" xmlns="http://www.w3.org/2005/xpath-functions">ROOM_STAY_DURATION_UNIT_DAY</string>
                                        <!-- Is Confidential -->
                                        <boolean key="isConfidential" xmlns="http://www.w3.org/2005/xpath-functions">false</boolean>
                                        <!-- Rates Array -->
                                        <array key="rates" xmlns="http://www.w3.org/2005/xpath-functions">
                                            <map xmlns="http://www.w3.org/2005/xpath-functions">
                                                <!-- Amount -->
                                                <map key="amount" xmlns="http://www.w3.org/2005/xpath-functions">
                                                    <xsl:variable name="rateAmount" select="if ($reservationData/fn:number[@key='forecastrategross']) then $reservationData/fn:number[@key='forecastrategross'] else 0"/>
                                                    <xsl:variable name="nanosValue" select="($rateAmount - floor($rateAmount)) * 1000000000"/>
                                                    <string key="currency" xmlns="http://www.w3.org/2005/xpath-functions">
                                                        <xsl:variable name="rateCurrency" select="if ($reservationData/fn:string[@key='currency']) then $reservationData/fn:string[@key='currency'] else 'USD'"/>
                                                        <xsl:value-of select="concat('EXCHANGE_RATE_CURRENCY_CODE_', upper-case($rateCurrency))"/>
                                                    </string>
                                                    <string key="units" xmlns="http://www.w3.org/2005/xpath-functions">
                                                        <xsl:value-of select="string(floor($rateAmount))"/>
                                                    </string>
                                                    <number key="nanos" xmlns="http://www.w3.org/2005/xpath-functions">
                                                        <xsl:choose>
                                                            <xsl:when test="$nanosValue != 0">
                                                                <xsl:value-of select="format-number($nanosValue, '000000000')"/>
                                                            </xsl:when>
                                                            <xsl:otherwise>000000000</xsl:otherwise>
                                                        </xsl:choose>
                                                    </number>
                                                </map>
                                                <!-- Start Date -->
                                                <map key="startDate" xmlns="http://www.w3.org/2005/xpath-functions">
                                                    <xsl:variable name="startDate" select="if (fn:string[@key='datefrom']) then fn:string[@key='datefrom'] else current-date()"/>
                                                    <xsl:variable name="parsedDate" select="if (contains($startDate, '-')) then xs:date($startDate) else current-date()"/>
                                                    <number key="year" xmlns="http://www.w3.org/2005/xpath-functions">
                                                        <xsl:value-of select="year-from-date($parsedDate)"/>
                                                    </number>
                                                    <number key="month" xmlns="http://www.w3.org/2005/xpath-functions">
                                                        <xsl:value-of select="month-from-date($parsedDate)"/>
                                                    </number>
                                                    <number key="day" xmlns="http://www.w3.org/2005/xpath-functions">
                                                        <xsl:value-of select="day-from-date($parsedDate)"/>
                                                    </number>
                                                </map>
                                                <!-- Duration Value -->
                                                <number key="durationValue" xmlns="http://www.w3.org/2005/xpath-functions">
                                                    <xsl:value-of select="if (fn:number[@key='noofnights']) then fn:number[@key='noofnights'] else 1"/>
                                                </number>
                                                <!-- Duration Unit -->
                                                <string key="durationUnit" xmlns="http://www.w3.org/2005/xpath-functions">ROOM_STAY_DURATION_UNIT_DAY</string>
                                    </map>
                                </array>
                                    </map>
                                </array>
                                <!-- Checked In By -->
                                <xsl:if test="$reservationData/fn:string[@key='checkedinby'] != ''">
                                    <string key="checkedInBy" xmlns="http://www.w3.org/2005/xpath-functions">
                                        <xsl:value-of select="$reservationData/fn:string[@key='checkedinby']"/>
                                    </string>
                                </xsl:if>
                                <!-- Room Stay Services -->
                                <array key="roomStayServices" xmlns="http://www.w3.org/2005/xpath-functions">
                                    <xsl:for-each select="fn:map[@key='ROOMSTAYSERVICES']/fn:map[@key='ROOMSTAYSERVICE']">
                                        <map xmlns="http://www.w3.org/2005/xpath-functions">
                                            <string key="inventoryCode" xmlns="http://www.w3.org/2005/xpath-functions">
                                                <xsl:value-of select="fn:string[@key='inventorycode']"/>
                                            </string>
                                            <string key="description" xmlns="http://www.w3.org/2005/xpath-functions">
                                                <xsl:value-of select="fn:string[@key='description']"/>
                                            </string>
                                            <number key="numberOfUnits" xmlns="http://www.w3.org/2005/xpath-functions">1</number>
                                            <map key="revenueFromServiceBeforeTaxes" xmlns="http://www.w3.org/2005/xpath-functions">
                                                <string key="currency" xmlns="http://www.w3.org/2005/xpath-functions">EXCHANGE_RATE_CURRENCY_CODE_USD</string>
                                                <string key="units" xmlns="http://www.w3.org/2005/xpath-functions">
                                                    <xsl:value-of select="string(floor(fn:number[@key='price']))"/>
                                                </string>
                                                <number key="nanos" xmlns="http://www.w3.org/2005/xpath-functions">0</number>
                                            </map>
                                            <map key="revenueFromServiceAfterTaxes" xmlns="http://www.w3.org/2005/xpath-functions">
                                                <string key="currency" xmlns="http://www.w3.org/2005/xpath-functions">EXCHANGE_RATE_CURRENCY_CODE_USD</string>
                                                <string key="units" xmlns="http://www.w3.org/2005/xpath-functions">
                                                    <xsl:value-of select="string(floor(fn:number[@key='price']))"/>
                                                </string>
                                                <number key="nanos" xmlns="http://www.w3.org/2005/xpath-functions">0</number>
                                            </map>
                                        </map>
                                    </xsl:for-each>
                                </array>
                                <!-- Revenue From Other Spend - empty array as per sample -->
                                <array key="revenueFromOtherSpend" xmlns="http://www.w3.org/2005/xpath-functions"/>
                                <!-- Revenue From Taxes -->
                                <array key="revenueFromTaxes" xmlns="http://www.w3.org/2005/xpath-functions">
                                    <xsl:for-each select="$reservationData/fn:map[@key='TAXES']/fn:map[@key='TAX']">
                                        <map xmlns="http://www.w3.org/2005/xpath-functions">
                                            <string key="taxType" xmlns="http://www.w3.org/2005/xpath-functions">
                                                <xsl:value-of select="fn:string[@key='type']"/>
                                            </string>
                                            <map key="amount" xmlns="http://www.w3.org/2005/xpath-functions">
                                                <string key="currency" xmlns="http://www.w3.org/2005/xpath-functions">
                                                    <xsl:value-of select="concat('EXCHANGE_RATE_CURRENCY_CODE_', upper-case(fn:string[@key='currency']))"/>
                                                </string>
                                                <string key="units" xmlns="http://www.w3.org/2005/xpath-functions">
                                                    <xsl:value-of select="string(floor(fn:number[@key='amount']))"/>
                                                </string>
                                                <number key="nanos" xmlns="http://www.w3.org/2005/xpath-functions">000000000</number>
                                            </map>
                                        </map>
                                    </xsl:for-each>
                                </array>
                                <!-- Policies -->
                                <array key="policies" xmlns="http://www.w3.org/2005/xpath-functions">
                                    <xsl:for-each select="$reservationData/fn:map[@key='POLICIES']/fn:map[@key='POLICY']">
                                        <map xmlns="http://www.w3.org/2005/xpath-functions">
                                            <string key="text" xmlns="http://www.w3.org/2005/xpath-functions">
                                                <xsl:value-of select="fn:string[@key='text']"/>
                                            </string>
                                        </map>
                                    </xsl:for-each>
                                </array>
                                <!-- Notes -->
                                <array key="notes" xmlns="http://www.w3.org/2005/xpath-functions">
                                    <xsl:if test="$reservationData/fn:string[@key='commentcentral'] != ''">
                                        <map xmlns="http://www.w3.org/2005/xpath-functions">
                                            <string key="body" xmlns="http://www.w3.org/2005/xpath-functions">
                                                <xsl:value-of select="$reservationData/fn:string[@key='commentcentral']"/>
                                            </string>
                                        </map>
                                    </xsl:if>
                                    <xsl:if test="$reservationData/fn:string[@key='commenttechnical'] != ''">
                                        <map xmlns="http://www.w3.org/2005/xpath-functions">
                                            <string key="body" xmlns="http://www.w3.org/2005/xpath-functions">
                                                <xsl:value-of select="$reservationData/fn:string[@key='commenttechnical']"/>
                                            </string>
                                        </map>
                                    </xsl:if>
                                    <xsl:if test="$reservationData/fn:string[@key='note'] != ''">
                                        <map xmlns="http://www.w3.org/2005/xpath-functions">
                                            <string key="body" xmlns="http://www.w3.org/2005/xpath-functions">
                                                <xsl:value-of select="$reservationData/fn:string[@key='note']"/>
                                            </string>
                                        </map>
                                    </xsl:if>
                                    <xsl:if test="$reservationData/fn:string[@key='cancellationpolicy'] != ''">
                                        <map xmlns="http://www.w3.org/2005/xpath-functions">
                                            <string key="body" xmlns="http://www.w3.org/2005/xpath-functions">
                                                <xsl:value-of select="$reservationData/fn:string[@key='cancellationpolicy']"/>
                                            </string>
                                        </map>
                                    </xsl:if>
                                </array>
                                <!-- User Defined Fields -->
                                <array key="userDefinedFields" xmlns="http://www.w3.org/2005/xpath-functions"/>
                            </map>
                        </xsl:for-each>
                    </array>
                </map>
            </map>
        </map>
    </xsl:template>
    <!-- Helper templates -->
    <xsl:template name="generateId">
        <xsl:param name="objectName"/>
        <xsl:param name="accountId"/>
        <xsl:param name="sourceSystemRoomReservationId"/>
        <xsl:param name="sourceSystemId"/>
        <map key="{$objectName}" xmlns="http://www.w3.org/2005/xpath-functions">
            <string key="accountId" xmlns="http://www.w3.org/2005/xpath-functions">
                <xsl:value-of select="$accountId"/>
            </string>
            <string key="sourceSystemRoomReservationId" xmlns="http://www.w3.org/2005/xpath-functions">
                <xsl:value-of select="$sourceSystemRoomReservationId"/>
            </string>
            <number key="sourceSystemId" xmlns="http://www.w3.org/2005/xpath-functions">
                <xsl:choose>
                    <xsl:when test="$sourceSystemId != '' and $sourceSystemId != null">
                        <xsl:value-of select="number($sourceSystemId)"/>
                    </xsl:when>
                    <xsl:otherwise>0</xsl:otherwise>
                </xsl:choose>
            </number>
        </map>
    </xsl:template>
    <xsl:template name="generateSourceSystemType">
        <xsl:param name="sourceSystemType"/>
        <string key="sourceSystemType" xmlns="http://www.w3.org/2005/xpath-functions">
            <xsl:value-of select="$sourceSystemType"/>
        </string>
    </xsl:template>
    <xsl:template name="generateSourceSystemVendor">
        <xsl:param name="sourceSystemVendor"/>
        <string key="sourceSystemVendor" xmlns="http://www.w3.org/2005/xpath-functions">
            <xsl:value-of select="$sourceSystemVendor"/>
        </string>
    </xsl:template>
    <xsl:template name="generateSourceSystemProduct">
        <xsl:param name="sourceSystemProduct"/>
        <string key="sourceSystemProduct" xmlns="http://www.w3.org/2005/xpath-functions">
            <xsl:value-of select="$sourceSystemProduct"/>
        </string>
    </xsl:template>
    <xsl:template name="generateSourceSystemLastModifiedAt">
        <xsl:param name="sourceSystemLastModifiedAt"/>
        <string key="sourceSystemLastModifiedAt" xmlns="http://www.w3.org/2005/xpath-functions">
            <xsl:choose>
                <xsl:when test="$sourceSystemLastModifiedAt != ''">
                    <xsl:call-template name="formatToISO8601">
                        <xsl:with-param name="dateTimeValue" select="$sourceSystemLastModifiedAt"/>
                    </xsl:call-template>
                </xsl:when>
                <xsl:otherwise>
                    <xsl:value-of select="current-dateTime()"/>
                </xsl:otherwise>
            </xsl:choose>
        </string>
    </xsl:template>
    <xsl:template name="generateStatusCode">
        <xsl:param name="statusCode"/>
        <string key="statusCode" xmlns="http://www.w3.org/2005/xpath-functions">
            <xsl:value-of select="$statusCode"/>
        </string>
    </xsl:template>
    <xsl:template name="generateConfirmationCode">
        <xsl:param name="confirmationCode"/>
        <string key="confirmationCode" xmlns="http://www.w3.org/2005/xpath-functions">
            <xsl:value-of select="$confirmationCode"/>
        </string>
    </xsl:template>
    <xsl:template name="generateBookedAt">
        <xsl:param name="bookedAt"/>
        <string key="bookedAt" xmlns="http://www.w3.org/2005/xpath-functions">
            <xsl:choose>
                <xsl:when test="$bookedAt != ''">
                    <xsl:call-template name="formatToISO8601">
                        <xsl:with-param name="dateTimeValue" select="$bookedAt"/>
                    </xsl:call-template>
                </xsl:when>
                <xsl:otherwise>
                    <xsl:value-of select="current-dateTime()"/>
                </xsl:otherwise>
            </xsl:choose>
        </string>
    </xsl:template>
    <xsl:template name="generateReservationSource">
        <xsl:param name="reservationSource"/>
        <string key="reservationSource" xmlns="http://www.w3.org/2005/xpath-functions">
            <xsl:value-of select="$reservationSource"/>
        </string>
    </xsl:template>
    <xsl:template name="generateGuaranteeCode">
        <xsl:param name="guaranteeCode"/>
        <string key="guaranteeCode" xmlns="http://www.w3.org/2005/xpath-functions">
            <xsl:value-of select="$guaranteeCode"/>
        </string>
    </xsl:template>
    <xsl:template name="generateDate">
        <xsl:param name="objectName"/>
        <xsl:param name="dateValue"/>
        <map key="{$objectName}" xmlns="http://www.w3.org/2005/xpath-functions">
            <number key="year" xmlns="http://www.w3.org/2005/xpath-functions">
                <xsl:choose>
                    <xsl:when test="$dateValue != '' and string-length($dateValue) >= 10">
                        <xsl:value-of select="substring($dateValue, 1, 4)"/>
                    </xsl:when>
                    <xsl:otherwise>1900</xsl:otherwise>
                </xsl:choose>
            </number>
            <number key="month" xmlns="http://www.w3.org/2005/xpath-functions">
                <xsl:choose>
                    <xsl:when test="$dateValue != '' and string-length($dateValue) >= 10">
                        <xsl:value-of select="number(substring($dateValue, 6, 2))"/>
                    </xsl:when>
                    <xsl:otherwise>1</xsl:otherwise>
                </xsl:choose>
            </number>
            <number key="day" xmlns="http://www.w3.org/2005/xpath-functions">
                <xsl:choose>
                    <xsl:when test="$dateValue != '' and string-length($dateValue) >= 10">
                        <xsl:value-of select="number(substring($dateValue, 9, 2))"/>
                    </xsl:when>
                    <xsl:otherwise>1</xsl:otherwise>
                </xsl:choose>
            </number>
        </map>
    </xsl:template>
    <xsl:template name="generateNumberOfAdults">
        <xsl:param name="numberOfAdults"/>
        <number key="numberOfAdults" xmlns="http://www.w3.org/2005/xpath-functions">
            <xsl:choose>
                <xsl:when test="$numberOfAdults castable as xs:double">
                    <xsl:value-of select="$numberOfAdults"/>
                </xsl:when>
                <xsl:otherwise>0</xsl:otherwise>
            </xsl:choose>
        </number>
    </xsl:template>
    <xsl:template name="generateNumberOfChildren">
        <xsl:param name="numberOfChildren"/>
        <number key="numberOfChildren" xmlns="http://www.w3.org/2005/xpath-functions">
            <xsl:choose>
                <xsl:when test="$numberOfChildren castable as xs:double">
                    <xsl:value-of select="$numberOfChildren"/>
                </xsl:when>
                <xsl:otherwise>0</xsl:otherwise>
            </xsl:choose>
        </number>
    </xsl:template>
    <xsl:template name="generateNumberOfTeenagers">
        <xsl:param name="numberOfTeenagers"/>
        <number key="numberOfTeenagers" xmlns="http://www.w3.org/2005/xpath-functions">
            <xsl:choose>
                <xsl:when test="$numberOfTeenagers castable as xs:double">
                    <xsl:value-of select="$numberOfTeenagers"/>
                </xsl:when>
                <xsl:otherwise>0</xsl:otherwise>
            </xsl:choose>
        </number>
    </xsl:template>
    <xsl:template name="generateNumberOfInfants">
        <xsl:param name="numberOfInfants"/>
        <number key="numberOfInfants" xmlns="http://www.w3.org/2005/xpath-functions">
            <xsl:choose>
                <xsl:when test="$numberOfInfants castable as xs:double">
                    <xsl:value-of select="$numberOfInfants"/>
                </xsl:when>
                <xsl:otherwise>0</xsl:otherwise>
            </xsl:choose>
        </number>
    </xsl:template>
    <xsl:template name="generateRoomType">
        <xsl:param name="roomType"/>
        <string key="roomType" xmlns="http://www.w3.org/2005/xpath-functions">
            <xsl:value-of select="$roomType"/>
        </string>
    </xsl:template>
    <xsl:template name="generateRoomTypeChargeCode">
        <xsl:param name="roomTypeChargeCode"/>
        <string key="roomTypeChargeCode" xmlns="http://www.w3.org/2005/xpath-functions">
            <xsl:value-of select="$roomTypeChargeCode"/>
        </string>
    </xsl:template>
    <xsl:template name="generateRevenueObject">
        <xsl:param name="objectName"/>
        <xsl:param name="originalUnits"/>
        <xsl:param name="originalNanos"/>
        <xsl:param name="originalCurrency"/>
        <map key="{$objectName}" xmlns="http://www.w3.org/2005/xpath-functions">
            <string key="units" xmlns="http://www.w3.org/2005/xpath-functions">
                <xsl:choose>
                    <xsl:when test="$originalUnits castable as xs:double">
                        <xsl:value-of select="string(floor($originalUnits))"/>
                    </xsl:when>
                    <xsl:otherwise>0</xsl:otherwise>
                </xsl:choose>
            </string>
            <number key="nanos" xmlns="http://www.w3.org/2005/xpath-functions">
                <xsl:choose>
                    <xsl:when test="$originalNanos castable as xs:double">
                        <xsl:variable name="wholePart" select="floor($originalNanos)"/>
                        <xsl:variable name="decimalPart" select="$originalNanos - $wholePart"/>
                        <xsl:variable name="nanosValue" select="round($decimalPart * 1000000000)"/>
                        <xsl:choose>
                            <xsl:when test="$nanosValue != 0">
                                <xsl:value-of select="xs:integer($nanosValue)"/>
                            </xsl:when>
                            <xsl:otherwise>0</xsl:otherwise>
                        </xsl:choose>
                    </xsl:when>
                    <xsl:otherwise>0</xsl:otherwise>
                </xsl:choose>
            </number>
            <string key="currency" xmlns="http://www.w3.org/2005/xpath-functions">
                <xsl:choose>
                    <xsl:when test="starts-with($originalCurrency, 'EXCHANGE_RATE_CURRENCY_CODE_')">
                        <xsl:value-of select="$originalCurrency"/>
                    </xsl:when>
                    <xsl:when test="$originalCurrency != ''">
                        <xsl:value-of select="concat('EXCHANGE_RATE_CURRENCY_CODE_', upper-case($originalCurrency))"/>
                    </xsl:when>
                    <xsl:otherwise>EXCHANGE_RATE_CURRENCY_CODE_USD</xsl:otherwise>
                </xsl:choose>
            </string>
        </map>
    </xsl:template>
    <xsl:template name="generateRoomStayId">
        <xsl:param name="objectName"/>
        <xsl:param name="accountId"/>
        <xsl:param name="sourceSystemRoomReservationId"/>
        <xsl:param name="sourceSystemId"/>
        <xsl:param name="roomingListID"/>
        <map key="{$objectName}" xmlns="http://www.w3.org/2005/xpath-functions">
            <map key="roomReservationId" xmlns="http://www.w3.org/2005/xpath-functions">
                <string key="accountId" xmlns="http://www.w3.org/2005/xpath-functions">
                    <xsl:value-of select="$accountId"/>
                </string>
                <string key="sourceSystemRoomReservationId" xmlns="http://www.w3.org/2005/xpath-functions">
                    <xsl:value-of select="$sourceSystemRoomReservationId"/>
                </string>
                <number key="sourceSystemId" xmlns="http://www.w3.org/2005/xpath-functions">
                    <xsl:choose>
                        <xsl:when test="$sourceSystemId != '' and $sourceSystemId != null">
                            <xsl:value-of select="number($sourceSystemId)"/>
                        </xsl:when>
                        <xsl:otherwise>0</xsl:otherwise>
                    </xsl:choose>
                </number>
            </map>
            <string key="sourceSystemRoomStayId" xmlns="http://www.w3.org/2005/xpath-functions">
                <xsl:value-of select="concat($sourceSystemRoomReservationId, '-', $roomingListID)"/>
            </string>
        </map>
    </xsl:template>
    <xsl:template name="formatToISO8601">
        <xsl:param name="dateTimeValue"/>
        <xsl:choose>
            <!-- If already in ISO8601 format, return as is -->
            <xsl:when test="matches($dateTimeValue, '^\d{4}-\d{2}-\d{2}T\d{2}:\d{2}:\d{2}(\.\d{3})?Z?$')">
                <xsl:choose>
                    <xsl:when test="ends-with($dateTimeValue, 'Z')">
                        <xsl:value-of select="$dateTimeValue"/>
                    </xsl:when>
                    <xsl:when test="contains($dateTimeValue, '.')">
                        <xsl:value-of select="concat($dateTimeValue, 'Z')"/>
                    </xsl:when>
                    <xsl:otherwise>
                        <xsl:value-of select="concat($dateTimeValue, '.000Z')"/>
                    </xsl:otherwise>
                </xsl:choose>
            </xsl:when>
            <!-- Handle DD/MM/YYYY HH:MM:SS format -->
            <xsl:when test="matches($dateTimeValue, '^\d{2}/\d{2}/\d{4} \d{2}:\d{2}:\d{2}$')">
                <xsl:variable name="day" select="substring($dateTimeValue, 1, 2)"/>
                <xsl:variable name="month" select="substring($dateTimeValue, 4, 2)"/>
                <xsl:variable name="year" select="substring($dateTimeValue, 7, 4)"/>
                <xsl:variable name="time" select="substring($dateTimeValue, 12)"/>
                <xsl:value-of select="concat($year, '-', $month, '-', $day, 'T', $time, '.000Z')"/>
            </xsl:when>
            <!-- Handle DD/MM/YYYY format -->
            <xsl:when test="matches($dateTimeValue, '^\d{2}/\d{2}/\d{4}$')">
                <xsl:variable name="day" select="substring($dateTimeValue, 1, 2)"/>
                <xsl:variable name="month" select="substring($dateTimeValue, 4, 2)"/>
                <xsl:variable name="year" select="substring($dateTimeValue, 7, 4)"/>
                <xsl:value-of select="concat($year, '-', $month, '-', $day, 'T00:00:00.000Z')"/>
            </xsl:when>
            <!-- Handle YYYY-MM-DD format -->
            <xsl:when test="matches($dateTimeValue, '^\d{4}-\d{2}-\d{2}$')">
                <xsl:value-of select="concat($dateTimeValue, 'T00:00:00.000Z')"/>
            </xsl:when>
            <!-- Default: return original value -->
            <xsl:otherwise>
                <xsl:value-of select="$dateTimeValue"/>
            </xsl:otherwise>
        </xsl:choose>
    </xsl:template>
</xsl:transform>
