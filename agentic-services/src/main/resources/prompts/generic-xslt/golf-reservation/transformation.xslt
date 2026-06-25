<xsl:transform xmlns:xsl="http://www.w3.org/1999/XSL/Transform"
    xmlns:xs="http://www.w3.org/2001/XMLSchema" xmlns:fn="http://www.w3.org/2005/xpath-functions"
    xmlns:exsl="http://exslt.org/common" xmlns:fcn="http://www.revinate.com/2018/local-functions"
    xmlns:c="http://www.w3.org/1999/XSL/Transform" xmlns:res="reservation.fidelio.5.0"
    xmlns:udf="udf.fidelio.2.0" xmlns:udfdef="udfdefinition.fidelio.2.0"
    xmlns:jolt="http://revinate.com/xslt/functions" xmlns:prof="profile.fidelio.5.0"
    exclude-result-prefixes="xs fn fcn exsl" version="3.0">
    <xsl:output indent="yes" method="text"/>
    <!--Initialize parameters-->
    <xsl:param name="payload"/>
    <!-- Creation of variables from connection data (switch the comments when testing locally) -->
    <xsl:param name="cdata"/>
    <!--<xsl:variable name="timeZone"><xsl:value-of select="jolt:cdata($cdata, '$.timeZone')"/>
    </xsl:variable>-->
	<!---->
	<xsl:variable name="connectionAccountId">HART</xsl:variable>
	<xsl:variable name="remoteSystemType">GOLF</xsl:variable>
	<xsl:variable name="remoteSystemVendor">HART</xsl:variable>
    <xsl:variable name="timeZone">UTC</xsl:variable>
	<xsl:variable name="remoteSystemProduct">HART</xsl:variable>
	
	<!--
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
    <xsl:variable name="connectionRemoteSystemVersionNumber">
        <xsl:value-of select="0"/>
    </xsl:variable>
    <xsl:variable name="resultXML" select="json-to-xml($payload)"/>
    <xsl:template name="xsl:initial-template">
        <xsl:variable name="transformedXml">
            <xsl:call-template name="resultMessage"/>
        </xsl:variable>
        <xsl:copy-of select="$transformedXml"/>
    </xsl:template>
    <xsl:template name="resultMessage" match="/">
        <xsl:variable name="transformed-xml">
            <array xmlns="http://www.w3.org/2005/xpath-functions">
                <xsl:for-each select="$resultXML/fn:array/fn:map">
                    <map xmlns="http://www.w3.org/2005/xpath-functions">
                        <map key ="golfReservationUpdatedEvent" xmlns="http://www.w3.org/2005/xpath-functions">
                            <map key ="golfReservation" xmlns="http://www.w3.org/2005/xpath-functions">
                                <xsl:variable name="reservationStatus">
                                    <xsl:choose>
                                        <xsl:when test="*[@key='status'] = 'wait list'">
                                            <xsl:value-of select="'GOLF_RESERVATION_STATUS_CODE_WAIT_LISTED'"/>
                                        </xsl:when>
                                        <xsl:when test="*[@key='status'] = 'definite'">
                                            <xsl:value-of select="'GOLF_RESERVATION_STATUS_CODE_RESERVED'"/>
                                        </xsl:when>
                                        <xsl:when test="*[@key='status'] = 'no show'">
                                            <xsl:value-of select="'GOLF_RESERVATION_STATUS_CODE_NO_SHOW'"/>
                                        </xsl:when>
                                        <xsl:when test="*[@key='status'] = 'cancelled'">
                                            <xsl:value-of select="'GOLF_RESERVATION_STATUS_CODE_CANCELED'"/>
                                        </xsl:when>
                                        <xsl:when test="*[@key='status'] = 'refused'">
                                            <xsl:value-of select="'GOLF_RESERVATION_STATUS_CODE_REQUEST_DENIED'"/>
                                        </xsl:when>
                                        <xsl:when test="*[@key='status'] = 'check in'">
                                            <xsl:value-of select="'GOLF_RESERVATION_STATUS_CODE_CHECKED_IN'"/>
                                        </xsl:when>
                                        <xsl:when test="*[@key='status'] = 'check out'">
                                            <xsl:value-of select="'GOLF_RESERVATION_STATUS_CODE_COMPLETED'"/>
                                        </xsl:when>
                                        <xsl:when test="*[@key='status'] = 'turned away'">
                                            <xsl:value-of select="'GOLF_RESERVATION_STATUS_CODE_REQUEST_DENIED'"/>
                                        </xsl:when>
                                        <xsl:otherwise>
                                            <xsl:value-of select="'GOLF_RESERVATION_STATUS_CODE_RESERVED'"/>
                                        </xsl:otherwise>
                                    </xsl:choose>
                                </xsl:variable>
                                <xsl:call-template name="generateId">
                                    <xsl:with-param name="objectName" select="'id'"></xsl:with-param>
                                    <xsl:with-param name="accountId" select="$connectionAccountId"></xsl:with-param>
                                    <xsl:with-param name="sourceSystemGolfReservationId" select="*[@key='reservation_id']"></xsl:with-param>
                                    <xsl:with-param name="sourceSystemId" select="$connectionRemoteSystemVersionNumber"></xsl:with-param>
                                </xsl:call-template>
                                <xsl:if test="*[@key='external_id'] !=''">
                                    <array key="externalIds">
                                        <map>
                                            <string key="externalId" xmlns="http://www.w3.org/2005/xpath-functions">
                                                <xsl:value-of select="*[@key='external_id']"></xsl:value-of>
                                            </string>
                                        </map>
                                    </array>
                                </xsl:if>
                                <xsl:call-template name="generateSourceSystemType">
                                    <xsl:with-param name="sourceSystemType" select="'GOLF_RESERVATION_SOURCE_SYSTEM_TYPE_PROPERTY_MANAGEMENT_SYSTEM'"></xsl:with-param>
                                </xsl:call-template>
                                <xsl:call-template name="generateSourceSystemVendor">
                                    <xsl:with-param name="sourceSystemVendor" select="$remoteSystemVendor"></xsl:with-param>
                                </xsl:call-template>
                                <xsl:call-template name="generateSourceSystemProduct">
                                    <xsl:with-param name="sourceSystemProduct" select="$remoteSystemProduct"></xsl:with-param>
                                </xsl:call-template>
                                <xsl:call-template name="generateSourceSystemCreatedAt">
                                    <xsl:with-param name="sourceSystemCreatedAt" select="fcn:get8601DateTimeZone(*[@key='booking_date'])"></xsl:with-param>
                                </xsl:call-template>
                                <xsl:call-template name="generateSourceSystemCreatedBy">
                                    <xsl:with-param name="sourceSystemCreatedBy" select="*[@key='booked_by']"></xsl:with-param>
                                </xsl:call-template>
                                <xsl:call-template name="generateSourceSystemLastModifiedAt">
                                    <xsl:with-param name="sourceSystemLastModifiedAt" select="fcn:get8601DateTimeZone(*[@key='last_updated_at'])"></xsl:with-param>
                                </xsl:call-template>
                                <xsl:call-template name="generateStatusCode">
                                    <xsl:with-param name="statusCode" select="$reservationStatus"></xsl:with-param>
                                </xsl:call-template>
                                <xsl:call-template name="generateBookedAt">
                                    <xsl:with-param name="bookedAt" select="fcn:get8601DateTimeZone(*[@key='booking_date'])"></xsl:with-param>
                                </xsl:call-template>
                                <xsl:call-template name="generateBookedBy">
                                    <xsl:with-param name="bookedBy" select="*[@key='booked_by']"></xsl:with-param>
                                </xsl:call-template>
                                <xsl:call-template name="generateMarket">
                                    <xsl:with-param name="market" select="*[@key='marketing']"></xsl:with-param>
                                </xsl:call-template>
                                <array key="teeTimes">
                                    <map>
                                        <map key="id">
                                            <map key="golfReservationId">
                                                <string key="sourceSystemGolfReservationId" xmlns="http://www.w3.org/2005/xpath-functions">
                                                    <xsl:value-of select="*[@key='reservation_id']"></xsl:value-of>
                                                </string>
                                            </map>
                                        </map>
                                        <xsl:call-template name="generateNumberOfAdults">
                                            <xsl:with-param name="numberOfAdults" select="*[@key='number_of_players']"></xsl:with-param>
                                        </xsl:call-template>
                                        <xsl:call-template name="generateGolfCourse">
                                            <xsl:with-param name="golfCourse" select="*[@key='Course_name']"></xsl:with-param>
                                        </xsl:call-template>
                                        <xsl:call-template name="generateCourseStartingArea">
                                            <xsl:with-param name="courseStartingArea" select="*[@key='course_starting_area']"></xsl:with-param>
                                        </xsl:call-template>
                                        <xsl:call-template name="generateNumberOfHoles">
                                            <xsl:with-param name="numberOfHoles" select="*[@key='number_of_holes']"></xsl:with-param>
                                        </xsl:call-template>
                                        <xsl:call-template name="generateStartAt">
                                            <xsl:with-param name="startAt" select="fcn:get8601DateTimeZone(concat(substring(*[@key='booking_date'], 1, 10), 'T', *[@key='reservation_date_time'], ':00'))"></xsl:with-param>
                                        </xsl:call-template>
                                        <xsl:call-template name="generateRateCode">
                                            <xsl:with-param name="rateCode" select="*[@key='rate_code']"></xsl:with-param>
                                        </xsl:call-template>
                                        <!-- PMS operates exclusively in UK so only accepts GBP -->
                                        <xsl:call-template name="generateRevenueObject">
                                            <xsl:with-param name="objectName" select="'revenueFromRateBeforeTaxes'"></xsl:with-param>
                                            <xsl:with-param name="originalUnits" select="*[@key='revenue']"></xsl:with-param>
                                            <xsl:with-param name="originalNanos" select="*[@key='revenue']"></xsl:with-param>
                                            <xsl:with-param name="originalCurrency">GBP</xsl:with-param>
                                        </xsl:call-template>
                                        <xsl:call-template name="generateRevenueObject">
                                            <xsl:with-param name="objectName" select="'revenueFromRateAfterTaxes'"></xsl:with-param>
                                            <xsl:with-param name="originalUnits" select="*[@key='revenue'] + *[@key='tax']"></xsl:with-param>
                                            <xsl:with-param name="originalNanos" select="*[@key='revenue'] + *[@key='tax']"></xsl:with-param>
                                            <xsl:with-param name="originalCurrency">GBP</xsl:with-param>
                                        </xsl:call-template>
                                        <xsl:if test="*[@key='other_revenue'] !='' and *[@key='other_revenue'] > 0">
                                            <array key="revenueFromOtherSpend">
                                                <map>
                                                    <xsl:call-template name="generateRevenueObject">
                                                        <xsl:with-param name="objectName" select="'revenueFromOtherSpendBeforeTaxes'"></xsl:with-param>
                                                        <xsl:with-param name="originalUnits" select="*[@key='other_revenue']"></xsl:with-param>
                                                        <xsl:with-param name="originalNanos" select="*[@key='other_revenue']"></xsl:with-param>
                                                        <xsl:with-param name="originalCurrency">GBP</xsl:with-param>
                                                    </xsl:call-template>
                                                </map>
                                            </array>
                                        </xsl:if>
                                        <xsl:if test="*[@key='tax'] !='' and *[@key='tax'] > 0">
                                            <array key="revenueFromTaxes">
                                                <map>
                                                    <xsl:call-template name="generateRevenueObject">
                                                        <xsl:with-param name="objectName" select="'revenueFromTax'"></xsl:with-param>
                                                        <xsl:with-param name="originalUnits" select="*[@key='tax']"></xsl:with-param>
                                                        <xsl:with-param name="originalNanos" select="*[@key='tax']"></xsl:with-param>
                                                        <xsl:with-param name="originalCurrency">GBP</xsl:with-param>
                                                    </xsl:call-template>
                                                </map>
                                            </array>
                                        </xsl:if>
                                        <xsl:call-template name="generateRevenueObject">
                                            <xsl:with-param name="objectName" select="'requiredDepositAmount'"></xsl:with-param>
                                            <xsl:with-param name="originalUnits" select="*[@key='required_deposit_amount']"></xsl:with-param>
                                            <xsl:with-param name="originalNanos" select="*[@key='required_deposit_amount']"></xsl:with-param>
                                            <xsl:with-param name="originalCurrency">GBP</xsl:with-param>
                                        </xsl:call-template>
                                        <xsl:call-template name="generateRevenueObject">
                                            <xsl:with-param name="objectName" select="'remainingBalance'"></xsl:with-param>
                                            <xsl:with-param name="originalUnits" select="*[@key='remaining_balance']"></xsl:with-param>
                                            <xsl:with-param name="originalNanos" select="*[@key='remaining_balance']"></xsl:with-param>
                                            <xsl:with-param name="originalCurrency">GBP</xsl:with-param>
                                        </xsl:call-template>
                                        <array key ="players">
                                            <map>
                                                <xsl:call-template name="generateIdProfile">
                                                    <xsl:with-param name="objectName" select="'id'"></xsl:with-param>
                                                    <xsl:with-param name="accountId" select="$connectionAccountId"></xsl:with-param>
                                                    <xsl:with-param name="sourceSystemProfileId" select="*[@key='profile']//*[@key='profileId'][1]"></xsl:with-param>
                                                    <xsl:with-param name="sourceSystemId" select="$connectionRemoteSystemVersionNumber"></xsl:with-param>
                                                </xsl:call-template>
                                                <xsl:call-template name="generateSourceSystemType">
                                                    <xsl:with-param name="sourceSystemType" select="'PROFILE_SOURCE_SYSTEM_TYPE_CUSTOMER_RELATIONSHIP_MANAGEMENT'"></xsl:with-param>
                                                </xsl:call-template>
                                                <xsl:call-template name="generateSourceSystemVendor">
                                                    <xsl:with-param name="sourceSystemVendor" select="$remoteSystemVendor"></xsl:with-param>
                                                </xsl:call-template>
                                                <xsl:call-template name="generateSourceSystemProduct">
                                                    <xsl:with-param name="sourceSystemProduct" select="$remoteSystemProduct"></xsl:with-param>
                                                </xsl:call-template>
                                                <xsl:call-template name="generateNamePrefix">
                                                    <xsl:with-param name="namePrefix" select="*[@key='profile']//*[@key='title']"/>
                                                </xsl:call-template>
                                                <xsl:call-template name="generateFirstName">
                                                    <xsl:with-param name="firstName" select="*[@key='profile']//*[@key='firstName']"/>
                                                </xsl:call-template>
                                                <xsl:call-template name="generateMiddleName">
                                                    <xsl:with-param name="middleName" select="*[@key='profile']//*[@key='middleName']"/>
                                                </xsl:call-template>
                                                <xsl:call-template name="generateLastName">
                                                    <xsl:with-param name="lastName" select="*[@key='profile']//*[@key='lastName']"/>
                                                </xsl:call-template>
                                                <xsl:call-template name="generateGender">
                                                    <xsl:with-param name="gender" select="*[@key='profile']//*[@key='gender']"/>
                                                </xsl:call-template>
                                                <xsl:variable name="birthday" select="*[@key='profile']//*[@key='dateOfBirth']"/>
                                                <xsl:variable name="day" select="substring-before(substring-after($birthday, ' '), ' ')"/>
                                                <xsl:variable name="year" select="substring-after(substring-after($birthday, ' '), ' ')"/>
                                                <xsl:variable name="month2" select="substring-before($birthday, ' ')"/>
                                                <xsl:variable name="month">
                                                    <xsl:choose>
                                                        <xsl:when test="$month2 = 'Jan'">
                                                            <xsl:value-of select="01"/>
                                                        </xsl:when>
                                                        <xsl:when test="$month2 = 'Feb'">
                                                            <xsl:value-of select="02"/>
                                                        </xsl:when>
                                                        <xsl:when test="$month2 = 'Mar'">
                                                            <xsl:value-of select="03"/>
                                                        </xsl:when>
                                                        <xsl:when test="$month2 = 'Apr'">
                                                            <xsl:value-of select="04"/>
                                                        </xsl:when>
                                                        <xsl:when test="$month2 = 'May'">
                                                            <xsl:value-of select="05"/>
                                                        </xsl:when>
                                                        <xsl:when test="$month2 = 'Jun'">
                                                            <xsl:value-of select="06"/>
                                                        </xsl:when>
                                                        <xsl:when test="$month2 = 'Jul'">
                                                            <xsl:value-of select="07"/>
                                                        </xsl:when>
                                                        <xsl:when test="$month2 = 'Aug'">
                                                            <xsl:value-of select="08"/>
                                                        </xsl:when>
                                                        <xsl:when test="$month2 = 'Sep'">
                                                            <xsl:value-of select="09"/>
                                                        </xsl:when>
                                                        <xsl:when test="$month2 = 'Oct'">
                                                            <xsl:value-of select="10"/>
                                                        </xsl:when>
                                                        <xsl:when test="$month2 = 'Nov'">
                                                            <xsl:value-of select="11"/>
                                                        </xsl:when>
                                                        <xsl:when test="$month2 = 'Dec'">
                                                            <xsl:value-of select="12"/>
                                                        </xsl:when>
                                                        <xsl:otherwise>
                                                            <xsl:value-of select="''"/>
                                                        </xsl:otherwise>
                                                    </xsl:choose>
                                                </xsl:variable>
                                                <xsl:call-template name="generateDateOfBirthday">
                                                    <xsl:with-param name="dateOfBirthDay" select="$day"/>
                                                    <xsl:with-param name="dateOfBirthMonth" select="$month"/>
                                                    <xsl:with-param name="dateOfBirthYear" select="$year"/>
                                                </xsl:call-template>
                                                <xsl:call-template name="generateCompanyName">
                                                    <xsl:with-param name="companyName" select="*[@key='profile']//*[@key='company_name']"></xsl:with-param>
                                                </xsl:call-template>
                                                <xsl:call-template name="generateLanguages">
                                                    <xsl:with-param name="languages" select="*[@key='profile']//*[@key='primaryLanguage']"></xsl:with-param>
                                                </xsl:call-template>
                                                <xsl:if test="*[@key='profile']//*[@key='emailAddresses']//*[@key='emailAddress'] != ''">
                                                    <array key ="emailAddresses">
                                                        <map>
                                                            <map key="emailAddress">
                                                                <xsl:call-template name="generateEmailAddressId">
                                                                    <xsl:with-param name="emailAddress" select="*[@key='profile']//*[@key='emailAddresses']//*[@key='emailAddress']"></xsl:with-param>
                                                                </xsl:call-template>
                                                            </map>
                                                            <string key="isPrimary" xmlns="http://www.w3.org/2005/xpath-functions">
                                                                <xsl:value-of select="*[@key='profile']//*[@key='emailAddresses']//*[@key='primary']"></xsl:value-of>
                                                            </string>
                                                            <string key="emailAddressTypeStrict" xmlns="http://www.w3.org/2005/xpath-functions">
                                                                <xsl:value-of select="'PROFILE_EMAIL_ADDRESS_TYPE_UNSPECIFIED'"></xsl:value-of>
                                                            </string>
                                                            <array key ="subscriptions">
                                                                <xsl:choose>
                                                                    <xsl:when test="*[@key='profile']//*[@key='SubStatus'] = 'Contact'">
                                                                        <xsl:call-template name="generateSubscriptions">
                                                                            <xsl:with-param name="subscriptionStatus" select="'CONTACT_METHOD_SUBSCRIPTION_STATUS_EXPLICIT_CONSENT'"></xsl:with-param>
                                                                            <xsl:with-param name="subscriptionSource" select="'CONTACT_METHOD_SUBSCRIPTION_SOURCE_UNSPECIFIED'"></xsl:with-param>
                                                                        </xsl:call-template>
                                                                    </xsl:when>
                                                                    <xsl:otherwise>
                                                                        <xsl:call-template name="generateSubscriptions">
                                                                            <xsl:with-param name="subscriptionStatus" select="'CONTACT_METHOD_SUBSCRIPTION_STATUS_UNSPECIFIED'"></xsl:with-param>
                                                                            <xsl:with-param name="subscriptionSource" select="'CONTACT_METHOD_SUBSCRIPTION_SOURCE_UNSPECIFIED'"></xsl:with-param>
                                                                        </xsl:call-template>
                                                                    </xsl:otherwise>
                                                                </xsl:choose>
                                                            </array>
                                                        </map>
                                                    </array>
                                                </xsl:if>
                                                <xsl:if test="*[@key='profile']//*[@key='phoneNumbers']//*[@key='phoneNumber'] != ''">
                                                    <array key ="phoneNumbers">
                                                        <map>
                                                            <map key="phoneNumber">
                                                                <xsl:call-template name="generatePhoneNumberId">
                                                                    <xsl:with-param name="phoneNumber" select="*[@key='profile']//*[@key='phoneNumbers']//*[@key='phoneNumber']"></xsl:with-param>
                                                                </xsl:call-template>
                                                            </map>
                                                            <string key="isPrimary" xmlns="http://www.w3.org/2005/xpath-functions">
                                                                <xsl:value-of select="*[@key='profile']//*[@key='phoneNumbers']//*[@key='primary']"></xsl:value-of>
                                                            </string>
                                                            <string key="phoneNumberTechnologyTypeLoose" xmlns="http://www.w3.org/2005/xpath-functions">
                                                                <xsl:value-of select="*[@key='profile']//*[@key='phoneNumbers']//*[@key='phoneType']"></xsl:value-of>
                                                            </string>
                                                            <string key="phoneNumberTechnologyTypeStrict" xmlns="http://www.w3.org/2005/xpath-functions">
                                                                <xsl:value-of select="'PROFILE_PHONE_NUMBER_TECHNOLOGY_TYPE_UNSPECIFIED'"></xsl:value-of>
                                                            </string>
                                                        </map>
                                                    </array>
                                                </xsl:if>
                                                <xsl:if test="*[@key='profile']//*[@key='postalAddresses']//*[@key='address1'] != '' or *[@key='profile']//*[@key='postalAddresses']//*[@key='country'] != ''">
                                                    <array key ="postalAddresses">
                                                        <map>
                                                            <map key="postalAddress">
                                                                <xsl:call-template name="generatePostalAddressId">
                                                                    <xsl:with-param name="line1" select="*[@key='profile']//*[@key='postalAddresses']//*[@key='address1']"></xsl:with-param>
                                                                    <xsl:with-param name="line2" select="*[@key='profile']//*[@key='postalAddresses']//*[@key='address2']"></xsl:with-param>
                                                                    <xsl:with-param name="locality" select="*[@key='profile']//*[@key='postalAddresses']//*[@key='city']"></xsl:with-param>
                                                                    <xsl:with-param name="region" select="*[@key='profile']//*[@key='postalAddresses']//*[@key='state']"></xsl:with-param>
                                                                    <xsl:with-param name="country" select="*[@key='profile']//*[@key='postalAddresses']//*[@key='country']"></xsl:with-param>
                                                                    <xsl:with-param name="postalCode" select="*[@key='profile']//*[@key='postalAddresses']//*[@key='zipCode']"></xsl:with-param>
                                                                </xsl:call-template>
                                                            </map>
                                                            <string key="isPrimary" xmlns="http://www.w3.org/2005/xpath-functions">
                                                                <xsl:value-of select="*[@key='profile']//*[@key='postalAddresses']//*[@key='primary']"></xsl:value-of>
                                                            </string>
                                                        </map>
                                                    </array>
                                                </xsl:if>
                                            </map>
                                        </array>
                                        <!--end Players-->
                                     
                                    
                                    </map>
                                </array>
                                <!--End TeeTimes-->
                                <!--Endat is not used
                                <xsl:variable name="startDate" select="substring-before(*[@key='reservation_start_time'], 'T')"/><xsl:variable name="endTime" select="concat(*[@key='reservation_end_time'], ':00.000')"/><xsl:variable name="end_DateTime" select="fcn:get8601DateTimeZone(concat($startDate, 'T', $endTime))" /><xsl:call-template name="generateEndAt"><xsl:with-param name="endAt" select="$end_DateTime"></xsl:with-param></xsl:call-template>
                                -->
                                <xsl:if test="*[@key='reservation_notes'] !=''">
                                    <array key ="notes">
                                        <xsl:call-template name="generateNotes">
                                            <xsl:with-param name="body" select="*[@key='reservation_notes']"></xsl:with-param>
                                            <xsl:with-param name="type" select="'notes'"></xsl:with-param>
                                        </xsl:call-template>
                                    </array>
                                </xsl:if>
                                <array key ="userDefinedFields">

                                </array>
                            </map>
                        </map>
                        <!--</map>-->
                    
                    
                    
                    
                    
                    
                    </map>
                </xsl:for-each>
            </array>
        </xsl:variable>
        <xsl:copy-of select="xml-to-json($transformed-xml, map { 'indent' : true(), 'escape' : false() })"/>
    </xsl:template>
    <!--    Define Reservation Related Templates-->
    <!--Template that defines the ID object -->
    <xsl:template name="generateId">
        <xsl:param name="objectName"></xsl:param>
        <xsl:param name="accountId"></xsl:param>
        <xsl:param name="sourceSystemGolfReservationId"></xsl:param>
        <xsl:param name="sourceSystemId"></xsl:param>
        <!--     <xsl:param name="sourceSystemId"></xsl:param> //double check if we need to fill in the systemVersion-->
        <map key="{$objectName}" xmlns ="http://www.w3.org/2005/xpath-functions">
            <string key="accountId" xmlns="http://www.w3.org/2005/xpath-functions">
                <xsl:value-of select="$connectionAccountId"></xsl:value-of>
            </string>
            <string key="sourceSystemGolfReservationId" xmlns="http://www.w3.org/2005/xpath-functions">
                <xsl:value-of select="$sourceSystemGolfReservationId"></xsl:value-of>
            </string>
            <string key="sourceSystemId" xmlns="http://www.w3.org/2005/xpath-functions">
                <xsl:choose>
                    <xsl:when test="$connectionRemoteSystemVersionNumber = ''">0</xsl:when>
                    <xsl:otherwise>
                        <xsl:value-of select="$connectionRemoteSystemVersionNumber"/>
                    </xsl:otherwise>
                </xsl:choose>
            </string>
        </map>
    </xsl:template>
    <!--Template that defines the externalId object -->
    <xsl:template name="generateExternalId">
        <xsl:param name="objectName"></xsl:param>
        <xsl:param name="externalId"></xsl:param>
        <xsl:param name="externalIdType"></xsl:param>
        <xsl:param name="externalSystemProduct"></xsl:param>
        <xsl:param name="isGuestFacing"></xsl:param>
        <xsl:if test="$externalId != ''">
            <map xmlns ="http://www.w3.org/2005/xpath-functions">
                <string key="externalId" xmlns="http://www.w3.org/2005/xpath-functions">
                    <xsl:value-of select="$externalId"></xsl:value-of>
                </string>
                <xsl:if test="$externalIdType != ''">
                    <string key="externalIdType" xmlns="http://www.w3.org/2005/xpath-functions">
                        <xsl:value-of select="$externalIdType"></xsl:value-of>
                    </string>
                </xsl:if>
                <xsl:if test="$externalSystemProduct != ''">
                    <string key="externalSystemProduct" xmlns="http://www.w3.org/2005/xpath-functions">
                        <xsl:value-of select="$externalSystemProduct"></xsl:value-of>
                    </string>
                </xsl:if>
                <xsl:if test="$isGuestFacing != ''">
                    <string key="isGuestFacing">
                        <xsl:value-of select="$isGuestFacing"/>
                    </string>
                </xsl:if>
            </map>
        </xsl:if>
    </xsl:template>
    <!--Template that defines the sourceSystemType -->
    <xsl:template name="generateSourceSystemType">
        <xsl:param name="sourceSystemType"></xsl:param>
        <xsl:if test="$sourceSystemType != ''">
            <string key="sourceSystemType" xmlns="http://www.w3.org/2005/xpath-functions">
                <xsl:value-of select="$sourceSystemType"></xsl:value-of>
            </string>
        </xsl:if>
    </xsl:template>
    <!--Template that defines the sourceSystemVendor -->
    <xsl:template name="generateSourceSystemVendor">
        <xsl:param name="sourceSystemVendor"></xsl:param>
        <xsl:if test="$sourceSystemVendor != ''">
            <string key="sourceSystemVendor" xmlns="http://www.w3.org/2005/xpath-functions">
                <xsl:value-of select="$sourceSystemVendor"></xsl:value-of>
            </string>
        </xsl:if>
    </xsl:template>
    <!--Template that defines the sourceSystemProduct -->
    <xsl:template name="generateSourceSystemProduct">
        <xsl:param name="sourceSystemProduct"></xsl:param>
        <xsl:if test="$sourceSystemProduct != ''">
            <string key="sourceSystemProduct" xmlns="http://www.w3.org/2005/xpath-functions">
                <xsl:value-of select="$sourceSystemProduct"></xsl:value-of>
            </string>
        </xsl:if>
    </xsl:template>
    <!--Template that defines the sourceSystemCreatedAt -->
    <xsl:template name="generateSourceSystemCreatedAt">
        <xsl:param name="sourceSystemCreatedAt"></xsl:param>
        <xsl:if test="$sourceSystemCreatedAt != ''">
            <string key="sourceSystemCreatedAt" xmlns="http://www.w3.org/2005/xpath-functions">
                <xsl:value-of select="$sourceSystemCreatedAt"></xsl:value-of>
            </string>
        </xsl:if>
    </xsl:template>
    <!--Template that defines the sourceSystemCreatedBy -->
    <xsl:template name="generateSourceSystemCreatedBy">
        <xsl:param name="sourceSystemCreatedBy"></xsl:param>
        <xsl:if test="$sourceSystemCreatedBy != ''">
            <string key="sourceSystemCreatedBy" xmlns="http://www.w3.org/2005/xpath-functions">
                <xsl:value-of select="$sourceSystemCreatedBy"></xsl:value-of>
            </string>
        </xsl:if>
    </xsl:template>
    <!--Template that defines the sourceSystemLastModifiedAt -->
    <xsl:template name="generateSourceSystemLastModifiedAt">
        <xsl:param name="sourceSystemLastModifiedAt"></xsl:param>
        <xsl:if test="$sourceSystemLastModifiedAt != ''">
            <string key="sourceSystemLastModifiedAt" xmlns="http://www.w3.org/2005/xpath-functions">
                <xsl:value-of select="$sourceSystemLastModifiedAt"></xsl:value-of>
            </string>
        </xsl:if>
    </xsl:template>
    <!--Template that defines the sourceSystemLastModifiedBy -->
    <xsl:template name="generateSourceSystemLastModifiedBy">
        <xsl:param name="sourceSystemLastModifiedBy"></xsl:param>
        <xsl:if test="$sourceSystemLastModifiedBy != ''">
            <string key="sourceSystemLastModifiedBy" xmlns="http://www.w3.org/2005/xpath-functions">
                <xsl:value-of select="$sourceSystemLastModifiedBy"></xsl:value-of>
            </string>
        </xsl:if>
    </xsl:template>
    <!--Template that defines the statusCode -->
    <xsl:template name="generateStatusCode">
        <xsl:param name="statusCode"></xsl:param>
        <xsl:if test="$statusCode != ''">
            <string key="statusCode" xmlns="http://www.w3.org/2005/xpath-functions">
                <xsl:value-of select="$statusCode"></xsl:value-of>
            </string>
        </xsl:if>
    </xsl:template>
    <!--Template that defines the bookedAt -->
    <xsl:template name="generateBookedAt">
        <xsl:param name="bookedAt"></xsl:param>
        <xsl:if test="$bookedAt != ''">
            <string key="bookedAt" xmlns="http://www.w3.org/2005/xpath-functions">
                <xsl:value-of select="$bookedAt"></xsl:value-of>
            </string>
        </xsl:if>
    </xsl:template>
    <!--Template that defines the bookedBy -->
    <xsl:template name="generateBookedBy">
        <xsl:param name="bookedBy"></xsl:param>
        <xsl:if test="$bookedBy != ''">
            <string key="bookedBy" xmlns="http://www.w3.org/2005/xpath-functions">
                <xsl:value-of select="$bookedBy"></xsl:value-of>
            </string>
        </xsl:if>
    </xsl:template>
    <!--Template that defines the market -->
    <xsl:template name="generateMarket">
        <xsl:param name="market"></xsl:param>
        <xsl:if test="$market != ''">
            <string key="market" xmlns="http://www.w3.org/2005/xpath-functions">
                <xsl:value-of select="$market"></xsl:value-of>
            </string>
        </xsl:if>
    </xsl:template>
    <!--Template that defines the bookedBy -->
    <xsl:template name="generateReservationSource">
        <xsl:param name="reservationSource"></xsl:param>
        <xsl:if test="$reservationSource != ''">
            <string key="reservationSource" xmlns="http://www.w3.org/2005/xpath-functions">
                <xsl:value-of select="$reservationSource"></xsl:value-of>
            </string>
        </xsl:if>
    </xsl:template>
    <!--Template that defines the guaranteeCode -->
    <xsl:template name="generateGuaranteeCode">
        <xsl:param name="guaranteeCode"></xsl:param>
        <xsl:if test="$guaranteeCode != ''">
            <string key="guaranteeCode" xmlns="http://www.w3.org/2005/xpath-functions">
                <xsl:value-of select="$guaranteeCode"></xsl:value-of>
            </string>
        </xsl:if>
    </xsl:template>
    <!--Template that defines the blockCode -->
    <xsl:template name="generateBlockCode">
        <xsl:param name="blockCode"></xsl:param>
        <xsl:if test="$blockCode != ''">
            <string key="blockCode" xmlns="http://www.w3.org/2005/xpath-functions">
                <xsl:value-of select="$blockCode"></xsl:value-of>
            </string>
        </xsl:if>
    </xsl:template>
    <!--Template that defines the cancelationNumber -->
    <xsl:template name="generateCancelationNumber">
        <xsl:param name="cancelationNumber"></xsl:param>
        <xsl:if test="$cancelationNumber != ''">
            <string key="cancelationNumber" xmlns="http://www.w3.org/2005/xpath-functions">
                <xsl:value-of select="$cancelationNumber"></xsl:value-of>
            </string>
        </xsl:if>
    </xsl:template>
    <!--Template that defines the canceledAt -->
    <xsl:template name="generateCanceledAt">
        <xsl:param name="canceledAt"></xsl:param>
        <xsl:if test="$canceledAt != ''">
            <string key="canceledAt" xmlns="http://www.w3.org/2005/xpath-functions">
                <xsl:value-of select="$canceledAt"></xsl:value-of>
            </string>
        </xsl:if>
    </xsl:template>
    <!--Template that defines the canceledBy -->
    <xsl:template name="generateCanceledBy">
        <xsl:param name="canceledBy"></xsl:param>
        <xsl:if test="$canceledBy != ''">
            <string key="canceledBy" xmlns="http://www.w3.org/2005/xpath-functions">
                <xsl:value-of select="$canceledBy"></xsl:value-of>
            </string>
        </xsl:if>
    </xsl:template>
    <!--Template that defines the startAt -->
    <xsl:template name="generateStartAt">
        <xsl:param name="startAt"></xsl:param>
        <xsl:if test="$startAt != ''">
            <string key="startAt" xmlns="http://www.w3.org/2005/xpath-functions">
                <xsl:value-of select="$startAt"></xsl:value-of>
            </string>
        </xsl:if>
    </xsl:template>
    <!--Template that defines the actualStartAt -->
    <xsl:template name="generateActualStartAt">
        <xsl:param name="actualStartAt"></xsl:param>
        <xsl:if test="$actualStartAt != ''">
            <string key="actualStartAt" xmlns="http://www.w3.org/2005/xpath-functions">
                <xsl:value-of select="$actualStartAt"></xsl:value-of>
            </string>
        </xsl:if>
    </xsl:template>
    <!--Template that defines the checkedInBy -->
    <xsl:template name="generateCheckedInBy">
        <xsl:param name="checkedInBy"></xsl:param>
        <xsl:if test="$checkedInBy != ''">
            <string key="checkedInBy" xmlns="http://www.w3.org/2005/xpath-functions">
                <xsl:value-of select="$checkedInBy"></xsl:value-of>
            </string>
        </xsl:if>
    </xsl:template>
    <!--Template that defines the endAt -->
    <xsl:template name="generateEndAt">
        <xsl:param name="endAt"></xsl:param>
        <xsl:if test="$endAt !=''">
            <string key="endAt" xmlns="http://www.w3.org/2005/xpath-functions">
                <xsl:value-of select="$endAt"></xsl:value-of>
            </string>
        </xsl:if>
    </xsl:template>
    <!--Template that defines the actualEndAt -->
    <xsl:template name="generateActualEndAt">
        <xsl:param name="actualEndAt"></xsl:param>
        <xsl:if test="$actualEndAt != ''">
            <string key="actualEndAt" xmlns="http://www.w3.org/2005/xpath-functions">
                <xsl:value-of select="$actualEndAt"></xsl:value-of>
            </string>
        </xsl:if>
    </xsl:template>
    <!--Template that defines the checkedOutBy -->
    <xsl:template name="generateCheckedOutBy">
        <xsl:param name="checkedOutBy"></xsl:param>
        <xsl:if test="$checkedOutBy != ''">
            <string key="checkedOutBy" xmlns="http://www.w3.org/2005/xpath-functions">
                <xsl:value-of select="$checkedOutBy"></xsl:value-of>
            </string>
        </xsl:if>
    </xsl:template>
    <!--Template that defines the numberOfInfants -->
    <xsl:template name="generateNumberOfInfants">
        <xsl:param name="numberOfInfants"></xsl:param>
        <xsl:if test="$numberOfInfants != ''">
            <string key="numberOfInfants" xmlns="http://www.w3.org/2005/xpath-functions">
                <xsl:value-of select="$numberOfInfants"></xsl:value-of>
            </string>
        </xsl:if>
    </xsl:template>
    <!--Template that defines the numberOfChildren -->
    <xsl:template name="generateNumberOfChildren">
        <xsl:param name="numberOfChildren"></xsl:param>
        <xsl:if test="$numberOfChildren != ''">
            <string key="numberOfChildren" xmlns="http://www.w3.org/2005/xpath-functions">
                <xsl:value-of select="$numberOfChildren"></xsl:value-of>
            </string>
        </xsl:if>
    </xsl:template>
    <!--Template that defines the numberOfTeenagers -->
    <xsl:template name="generateNumberOfTeenagers">
        <xsl:param name="numberOfTeenagers"></xsl:param>
        <xsl:if test="$numberOfTeenagers != ''">
            <string key="numberOfTeenagers" xmlns="http://www.w3.org/2005/xpath-functions">
                <xsl:value-of select="$numberOfTeenagers"></xsl:value-of>
            </string>
        </xsl:if>
    </xsl:template>
    <!--Template that defines the numberOfAdults -->
    <xsl:template name="generateNumberOfAdults">
        <xsl:param name="numberOfAdults"></xsl:param>
        <xsl:if test="$numberOfAdults != ''">
            <string key="numberOfAdults" xmlns="http://www.w3.org/2005/xpath-functions">
                <xsl:value-of select="$numberOfAdults"></xsl:value-of>
            </string>
        </xsl:if>
    </xsl:template>
    <!--Template that defines the numberOfSeniors -->
    <xsl:template name="generateNumberOfSeniors">
        <xsl:param name="numberOfSeniors"></xsl:param>
        <xsl:if test="$numberOfSeniors != ''">
            <string key="numberOfSeniors" xmlns="http://www.w3.org/2005/xpath-functions">
                <xsl:value-of select="$numberOfSeniors"></xsl:value-of>
            </string>
        </xsl:if>
    </xsl:template>
    <!--Template that defines the golfCourse -->
    <xsl:template name="generateGolfCourse">
        <xsl:param name="golfCourse"></xsl:param>
        <xsl:if test="$golfCourse != ''">
            <string key="golfCourse" xmlns="http://www.w3.org/2005/xpath-functions">
                <xsl:value-of select="$golfCourse"></xsl:value-of>
            </string>
        </xsl:if>
    </xsl:template>
    <!--Template that defines the courseStartingArea -->
    <xsl:template name="generateCourseStartingArea">
        <xsl:param name="courseStartingArea"></xsl:param>
        <xsl:if test="$courseStartingArea != ''">
            <string key="courseStartingArea" xmlns="http://www.w3.org/2005/xpath-functions">
                <xsl:value-of select="$courseStartingArea"></xsl:value-of>
            </string>
        </xsl:if>
    </xsl:template>
    <!--Template that defines the numberOfHoles -->
    <xsl:template name="generateNumberOfHoles">
        <xsl:param name="numberOfHoles"></xsl:param>
        <xsl:if test="$numberOfHoles != ''">
            <string key="numberOfHoles" xmlns="http://www.w3.org/2005/xpath-functions">
                <xsl:value-of select="$numberOfHoles"></xsl:value-of>
            </string>
        </xsl:if>
    </xsl:template>
    <!--Template that defines the rateCode -->
    <xsl:template name="generateRateCode">
        <xsl:param name="rateCode"></xsl:param>
        <xsl:if test="$rateCode != ''">
            <string key="rateCode" xmlns="http://www.w3.org/2005/xpath-functions">
                <xsl:value-of select="$rateCode"></xsl:value-of>
            </string>
        </xsl:if>
    </xsl:template>
    <!--Template that defines the occasion -->
    <xsl:template name="generateOccasion">
        <xsl:param name="occasion"></xsl:param>
        <xsl:if test="$occasion != ''">
            <string key="occasion" xmlns="http://www.w3.org/2005/xpath-functions">
                <xsl:value-of select="$occasion"></xsl:value-of>
            </string>
        </xsl:if>
    </xsl:template>
    <!--Template that defines the tableNumbers -->
    <xsl:template name="generateTableNumbers">
        <xsl:param name="tableNumber"></xsl:param>
        <xsl:param name="totalSeats"></xsl:param>
        <map xmlns ="http://www.w3.org/2005/xpath-functions">
            <xsl:if test="$tableNumber != ''">
                <string key="tableNumber" xmlns="http://www.w3.org/2005/xpath-functions">
                    <xsl:value-of select="$tableNumber"></xsl:value-of>
                </string>
            </xsl:if>
            <xsl:if test="$totalSeats != ''">
                <string key="totalSeats" xmlns="http://www.w3.org/2005/xpath-functions">
                    <xsl:value-of select="$totalSeats"></xsl:value-of>
                </string>
            </xsl:if>
        </map>
    </xsl:template>
    <!--Template that defines the servedBy -->
    <xsl:template name="generateServedBy">
        <xsl:param name="servedBy"></xsl:param>
        <xsl:if test="$servedBy != ''">
            <string key="servedBy" xmlns="http://www.w3.org/2005/xpath-functions">
                <xsl:value-of select="$servedBy"></xsl:value-of>
            </string>
        </xsl:if>
    </xsl:template>
    <!--Template that defines the referenceCode -->
    <xsl:template name="generateReferenceCode">
        <xsl:param name="referenceCode"></xsl:param>
        <xsl:if test="$referenceCode != ''">
            <string key="referenceCode" xmlns="http://www.w3.org/2005/xpath-functions">
                <xsl:value-of select="$referenceCode"></xsl:value-of>
            </string>
        </xsl:if>
    </xsl:template>
    <!--Template that defines the revenue objects -->
    <xsl:template name="generateRevenueObject">
        <xsl:param name="objectName"></xsl:param>
        <xsl:param name="originalCurrency"></xsl:param>
        <xsl:param name="originalUnits"></xsl:param>
        <xsl:param name="originalNanos"></xsl:param>
        <xsl:if test="string-length(string($originalUnits)) > 0  and number($originalUnits) != 0">
            <map key="{$objectName}" xmlns="http://www.w3.org/2005/xpath-functions">
                <xsl:if test="$originalCurrency != ''">
                    <string key="currency" xmlns="http://www.w3.org/2005/xpath-functions">
                        <xsl:value-of select="concat('EXCHANGE_RATE_CURRENCY_CODE_',$originalCurrency)"></xsl:value-of>
                    </string>
                </xsl:if>
                <string key="units" xmlns="http://www.w3.org/2005/xpath-functions">
                    <xsl:value-of select="substring-before(format-number(xs:double($originalUnits), '0.00'), '.')"></xsl:value-of>
                </string>
                <string key="nanos" xmlns="http://www.w3.org/2005/xpath-functions">
                    <xsl:choose>
                        <xsl:when test="number($originalUnits) &lt; 0 and substring-after($originalUnits, '.') !=''">
                            <!-- Apply minus sign if originalUnits is negative -->
                            <xsl:value-of select="concat('-', substring-after(format-number(abs($originalNanos), '#.000000000'), '.'))"></xsl:value-of>
                        </xsl:when>
                        <xsl:otherwise>
                            <xsl:value-of select="substring-after(format-number($originalNanos, '#.000000000'), '.')"></xsl:value-of>
                        </xsl:otherwise>
                    </xsl:choose>
                </string>
            </map>
        </xsl:if>
    </xsl:template>
    <!--Template that defines the revenue from taxes object -->
    <xsl:template name="generateRevenueTaxObject">
        <xsl:param name="objectName"></xsl:param>
        <xsl:param name="taxType"></xsl:param>
        <xsl:param name="originalCurrency"></xsl:param>
        <xsl:param name="originalUnits"></xsl:param>
        <xsl:param name="originalNanos"></xsl:param>
        <xsl:if test="string-length(string($originalUnits)) > 0  and number($originalUnits) != 0">
            <map xmlns ="http://www.w3.org/2005/xpath-functions">
                <string key="taxType" xmlns="http://www.w3.org/2005/xpath-functions">
                    <xsl:value-of select="$taxType"></xsl:value-of>
                </string>
                <map key="{$objectName}" xmlns ="http://www.w3.org/2005/xpath-functions">
                    <xsl:if test="$originalCurrency != ''">
                        <string key="currency" xmlns="http://www.w3.org/2005/xpath-functions">
                            <xsl:value-of select="concat('EXCHANGE_RATE_CURRENCY_CODE_',$originalCurrency)"></xsl:value-of>
                        </string>
                    </xsl:if>
                    <string key="units" xmlns="http://www.w3.org/2005/xpath-functions">
                        <xsl:value-of select="substring-before(format-number(xs:double($originalUnits), '0.00'), '.')"></xsl:value-of>
                    </string>
                    <string key="nanos" xmlns="http://www.w3.org/2005/xpath-functions">
                        <xsl:choose>
                            <xsl:when test="number($originalUnits) &lt; 0 and substring-after($originalUnits, '.') !=''">
                                <!-- Apply minus sign if originalUnits is negative -->
                                <xsl:value-of select="concat('-', substring-after(format-number(abs($originalNanos), '#.000000000'), '.'))"></xsl:value-of>
                            </xsl:when>
                            <xsl:otherwise>
                                <xsl:value-of select="substring-after(format-number($originalNanos, '#.000000000'), '.')"></xsl:value-of>
                            </xsl:otherwise>
                        </xsl:choose>
                    </string>
                </map>
            </map>
        </xsl:if>
    </xsl:template>
    <!--Template that defines the policy object -->
    <xsl:template name="generatePolicies">
        <xsl:param name="type"></xsl:param>
        <xsl:param name="text"></xsl:param>
        <xsl:if test="$text != ''">
            <map xmlns ="http://www.w3.org/2005/xpath-functions">
                <xsl:if test="$type">
                    <string key="type" xmlns="http://www.w3.org/2005/xpath-functions">
                        <xsl:value-of select="$type"></xsl:value-of>
                    </string>
                </xsl:if>
                <xsl:if test="$text">
                    <string key="text" xmlns="http://www.w3.org/2005/xpath-functions">
                        <xsl:value-of select="$text"></xsl:value-of>
                    </string>
                </xsl:if>
            </map>
        </xsl:if>
    </xsl:template>
    <!--Template that defines the notes object -->
    <xsl:template name="generateNotes">
        <xsl:param name="subject"></xsl:param>
        <xsl:param name="body"></xsl:param>
        <xsl:param name="type"></xsl:param>
        <xsl:param name="externalSourceCreatedAt"></xsl:param>
        <xsl:param name="externalSourceCreatedBy"></xsl:param>
        <xsl:param name="externalSourceLastModifiedAt"></xsl:param>
        <xsl:param name="externalSourceLastModifiedBy"></xsl:param>
        <xsl:if test="$subject != '' or $body !='' ">
            <map xmlns ="http://www.w3.org/2005/xpath-functions">
                <xsl:if test="$subject">
                    <string key="subject" xmlns="http://www.w3.org/2005/xpath-functions">
                        <xsl:value-of select="$subject"></xsl:value-of>
                    </string>
                </xsl:if>
                <xsl:if test="$body">
                    <string key="body" xmlns="http://www.w3.org/2005/xpath-functions">
                        <xsl:value-of select="$body"></xsl:value-of>
                    </string>
                </xsl:if>
                <xsl:if test="$type">
                    <string key="type" xmlns="http://www.w3.org/2005/xpath-functions">
                        <xsl:value-of select="$type"></xsl:value-of>
                    </string>
                </xsl:if>
                <xsl:if test="$externalSourceCreatedAt">
                    <string key="externalSourceCreatedAt" xmlns="http://www.w3.org/2005/xpath-functions">
                        <xsl:value-of select="$externalSourceCreatedAt"></xsl:value-of>
                    </string>
                </xsl:if>
                <xsl:if test="$externalSourceCreatedBy">
                    <string key="externalSourceCreatedBy" xmlns="http://www.w3.org/2005/xpath-functions">
                        <xsl:value-of select="$externalSourceCreatedBy"></xsl:value-of>
                    </string>
                </xsl:if>
                <xsl:if test="$externalSourceLastModifiedAt">
                    <string key="externalSourceLastModifiedAt" xmlns="http://www.w3.org/2005/xpath-functions">
                        <xsl:value-of select="$externalSourceLastModifiedAt"></xsl:value-of>
                    </string>
                </xsl:if>
                <xsl:if test="$externalSourceLastModifiedBy">
                    <string key="externalSourceLastModifiedBy" xmlns="http://www.w3.org/2005/xpath-functions">
                        <xsl:value-of select="$externalSourceLastModifiedBy"></xsl:value-of>
                    </string>
                </xsl:if>
            </map>
        </xsl:if>
    </xsl:template>
    <!--Template that defines the userDefinedFields object -->
    <xsl:template name="generateUserDefinedFields">
        <xsl:param name="name"></xsl:param>
        <xsl:param name="type"></xsl:param>
        <xsl:param name="value"></xsl:param>
        <xsl:if test="$value != ''">
            <map xmlns ="http://www.w3.org/2005/xpath-functions">
                <string key="name" xmlns="http://www.w3.org/2005/xpath-functions">
                    <xsl:value-of select="$name"></xsl:value-of>
                </string>
                <xsl:choose>
                    <xsl:when test="$type = ''">
                        <string key="valueString" xmlns="http://www.w3.org/2005/xpath-functions">
                            <xsl:value-of select="$value"/>
                        </string>
                    </xsl:when>
                    <xsl:when test="$type = 'valueRepeatedString'">
                        <map key="valueString" xmlns ="http://www.w3.org/2005/xpath-functions">
                            <string key="strings" xmlns="http://www.w3.org/2005/xpath-functions">
                                <xsl:value-of select="$value"/>
                            </string>
                        </map>
                    </xsl:when>
                    <xsl:when test="$type = 'valueDate'">
                        <xsl:call-template name="splitDate">
                            <xsl:with-param name="value" select="$value"/>
                            <xsl:with-param name="key" select="valueDate"/>
                        </xsl:call-template>
                    </xsl:when>
                    <xsl:otherwise>
                        <string key="{$type}" xmlns="http://www.w3.org/2005/xpath-functions">
                            <xsl:value-of select="$value"/>
                        </string>
                    </xsl:otherwise>
                </xsl:choose>
            </map>
        </xsl:if>
    </xsl:template>
    <!--    Define Profile Related Templates-->
    <!--Template that defines the ID object -->
    <xsl:template name="generateIdProfile">
        <xsl:param name="objectName"></xsl:param>
        <xsl:param name="accountId"></xsl:param>
        <xsl:param name="sourceSystemProfileId"></xsl:param>
        <xsl:param name="sourceSystemId"></xsl:param>
        <map key="{$objectName}" xmlns ="http://www.w3.org/2005/xpath-functions">
            <string key="accountId" xmlns="http://www.w3.org/2005/xpath-functions">
                <xsl:value-of select="$connectionAccountId"></xsl:value-of>
            </string>
            <string key="sourceSystemProfileId" xmlns="http://www.w3.org/2005/xpath-functions">
                <xsl:value-of select="$sourceSystemProfileId"></xsl:value-of>
            </string>
            <string key="sourceSystemId" xmlns="http://www.w3.org/2005/xpath-functions">
                <xsl:choose>
                    <xsl:when test="$connectionRemoteSystemVersionNumber = ''">0</xsl:when>
                    <xsl:otherwise>
                        <xsl:value-of select="$connectionRemoteSystemVersionNumber"/>
                    </xsl:otherwise>
                </xsl:choose>
            </string>
        </map>
    </xsl:template>
    <!--Template that defines the nameSalutation -->
    <xsl:template name="generateNameSalutation">
        <xsl:param name="nameSalutation"></xsl:param>
        <xsl:if test="$nameSalutation != ''">
            <string key="nameSalutation" xmlns="http://www.w3.org/2005/xpath-functions">
                <xsl:value-of select="$nameSalutation"></xsl:value-of>
            </string>
        </xsl:if>
    </xsl:template>
    <!--Template that defines the namePrefix -->
    <xsl:template name="generateNamePrefix">
        <xsl:param name="namePrefix"></xsl:param>
        <xsl:if test="$namePrefix != ''">
            <string key="namePrefix" xmlns="http://www.w3.org/2005/xpath-functions">
                <xsl:value-of select="$namePrefix"></xsl:value-of>
            </string>
        </xsl:if>
    </xsl:template>
    <!--Template that defines the firstName -->
    <xsl:template name="generateFirstName">
        <xsl:param name="firstName"></xsl:param>
        <xsl:if test="$firstName != ''">
            <string key="firstName" xmlns="http://www.w3.org/2005/xpath-functions">
                <xsl:value-of select="$firstName"></xsl:value-of>
            </string>
        </xsl:if>
    </xsl:template>
    <!--Template that defines the middleName -->
    <xsl:template name="generateMiddleName">
        <xsl:param name="middleName"></xsl:param>
        <xsl:if test="$middleName != ''">
            <string key="middleName" xmlns="http://www.w3.org/2005/xpath-functions">
                <xsl:value-of select="$middleName"></xsl:value-of>
            </string>
        </xsl:if>
    </xsl:template>
    <!--Template that defines the middleName -->
    <xsl:template name="generateLastName">
        <xsl:param name="lastName"></xsl:param>
        <xsl:if test="$lastName != ''">
            <string key="lastName" xmlns="http://www.w3.org/2005/xpath-functions">
                <xsl:value-of select="$lastName"></xsl:value-of>
            </string>
        </xsl:if>
    </xsl:template>
    <!--Template that defines the nameSuffix -->
    <xsl:template name="generateNameSuffix">
        <xsl:param name="nameSuffix"></xsl:param>
        <xsl:if test="$nameSuffix != ''">
            <string key="nameSuffix" xmlns="http://www.w3.org/2005/xpath-functions">
                <xsl:value-of select="$nameSuffix"></xsl:value-of>
            </string>
        </xsl:if>
    </xsl:template>
    <!--Template that defines the gender -->
    <xsl:template name="generateGender">
        <xsl:param name="gender"></xsl:param>
        <string key="gender" xmlns="http://www.w3.org/2005/xpath-functions">
            <xsl:choose>
                <xsl:when test="$gender = ''">
                    <xsl:value-of select="'PROFILE_GENDER_UNSPECIFIED'"/>
                </xsl:when>
                <xsl:when test="upper-case($gender) = 'FEMALE'">
                    <xsl:value-of select="'PROFILE_GENDER_FEMALE'"/>
                </xsl:when>
                <xsl:when test="upper-case($gender) = 'F'">
                    <xsl:value-of select="'PROFILE_GENDER_FEMALE'"/>
                </xsl:when>
                <xsl:when test="upper-case($gender) = 'WOMAN'">
                    <xsl:value-of select="'PROFILE_GENDER_FEMALE'"/>
                </xsl:when>
                <xsl:when test="upper-case($gender) = 'MALE'">
                    <xsl:value-of select="'PROFILE_GENDER_MALE'"/>
                </xsl:when>
                <xsl:when test="upper-case($gender) = 'MAN'">
                    <xsl:value-of select="'PROFILE_GENDER_MALE'"/>
                </xsl:when>
                <xsl:when test="upper-case($gender) = 'M'">
                    <xsl:value-of select="'PROFILE_GENDER_MALE'"/>
                </xsl:when>
                <xsl:when test="upper-case($gender) = 'OTHER'">
                    <xsl:value-of select="'PROFILE_GENDER_OTHER'"/>
                </xsl:when>
                <xsl:otherwise>
                    <xsl:value-of select="'PROFILE_GENDER_UNSPECIFIED'"/>
                </xsl:otherwise>
            </xsl:choose>
        </string>
    </xsl:template>
    <!--Template that defines the dateOfBirthday -->
    <xsl:template name="generateDateOfBirthday">
        <xsl:param name="dateOfBirthDay"></xsl:param>
        <xsl:param name="dateOfBirthMonth"></xsl:param>
        <xsl:param name="dateOfBirthYear"></xsl:param>
        <xsl:if test="$dateOfBirthDay != ''">
            <string key="dateOfBirthDay" xmlns="http://www.w3.org/2005/xpath-functions">
                <xsl:value-of select="$dateOfBirthDay"></xsl:value-of>
            </string>
        </xsl:if>
        <xsl:if test="$dateOfBirthMonth != ''">
            <string key="dateOfBirthMonth" xmlns="http://www.w3.org/2005/xpath-functions">
                <xsl:value-of select="$dateOfBirthMonth"></xsl:value-of>
            </string>
        </xsl:if>
        <xsl:if test="$dateOfBirthYear != ''">
            <string key="dateOfBirthYear" xmlns="http://www.w3.org/2005/xpath-functions">
                <xsl:value-of select="$dateOfBirthYear"></xsl:value-of>
            </string>
        </xsl:if>
    </xsl:template>
    <!--Template that defines the nationality -->
    <xsl:template name="generateNationality">
        <xsl:param name="nationality"></xsl:param>
        <xsl:if test="$nationality != ''">
            <string key="nationality" xmlns="http://www.w3.org/2005/xpath-functions">
                <xsl:value-of select="$nationality"></xsl:value-of>
            </string>
        </xsl:if>
    </xsl:template>
    <!--Template that defines the companyName -->
    <xsl:template name="generateCompanyName">
        <xsl:param name="companyName"></xsl:param>
        <xsl:if test="$companyName != ''">
            <string key="companyName" xmlns="http://www.w3.org/2005/xpath-functions">
                <xsl:value-of select="$companyName"></xsl:value-of>
            </string>
        </xsl:if>
    </xsl:template>
    <!--Template that defines the vipStatus -->
    <xsl:template name="generateVipStatus">
        <xsl:param name="vipStatus"></xsl:param>
        <xsl:if test="$vipStatus != ''">
            <string key="vipStatus" xmlns="http://www.w3.org/2005/xpath-functions">
                <xsl:value-of select="$vipStatus"></xsl:value-of>
            </string>
        </xsl:if>
    </xsl:template>
    <!--Template that defines the tags -->
    <xsl:template name="generateTags">
        <xsl:param name="tags"></xsl:param>
        <xsl:if test="$tags != ''">
            <array key = "tags" xmlns ="http://www.w3.org/2005/xpath-functions">
                <string>
                    <xsl:value-of select="$tags"></xsl:value-of>
                </string>
            </array>
        </xsl:if>
    </xsl:template>
    <!--Template that defines the languages -->
    <xsl:template name="generateLanguages">
        <xsl:param name="languages"></xsl:param>
        <xsl:if test="$languages != ''">
            <array key = "languages" xmlns ="http://www.w3.org/2005/xpath-functions">
                <string>
                    <xsl:value-of select="$languages"></xsl:value-of>
                </string>
            </array>
        </xsl:if>
    </xsl:template>
    <!--Template that defines the social media object -->
    <xsl:template name="generateSocialMediaAccounts">
        <xsl:param name="url"></xsl:param>
        <xsl:if test="$url != ''">
            <map xmlns ="http://www.w3.org/2005/xpath-functions">
                <string key="url" xmlns="http://www.w3.org/2005/xpath-functions">
                    <xsl:value-of select="$url"></xsl:value-of>
                </string>
            </map>
        </xsl:if>
    </xsl:template>
    <!--Template that defines the anniversaries object -->
    <xsl:template name="generateAnniversaries">
        <xsl:param name="type"></xsl:param>
        <xsl:param name="eventDateDay"></xsl:param>
        <xsl:param name="eventDateMonth"></xsl:param>
        <xsl:param name="eventDateYear"></xsl:param>
        <xsl:param name="note"></xsl:param>
        <xsl:if test="$eventDateDay != ''or $note !=''">
            <map xmlns ="http://www.w3.org/2005/xpath-functions">
                <xsl:if test="$type != ''">
                    <string key="type" xmlns="http://www.w3.org/2005/xpath-functions">
                        <xsl:value-of select="$type"></xsl:value-of>
                    </string>
                </xsl:if>
                <xsl:if test="$eventDateDay != ''">
                    <string key="eventDateDay" xmlns="http://www.w3.org/2005/xpath-functions">
                        <xsl:value-of select="$eventDateDay"></xsl:value-of>
                    </string>
                </xsl:if>
                <xsl:if test="$eventDateMonth != ''">
                    <string key="eventDateMonth" xmlns="http://www.w3.org/2005/xpath-functions">
                        <xsl:value-of select="$eventDateMonth"></xsl:value-of>
                    </string>
                </xsl:if>
                <xsl:if test="$eventDateYear != ''">
                    <string key="eventDateYear" xmlns="http://www.w3.org/2005/xpath-functions">
                        <xsl:value-of select="$eventDateYear"></xsl:value-of>
                    </string>
                </xsl:if>
                <xsl:if test="$note != ''">
                    <string key="note" xmlns="http://www.w3.org/2005/xpath-functions">
                        <xsl:value-of select="$note"></xsl:value-of>
                    </string>
                </xsl:if>
            </map>
        </xsl:if>
    </xsl:template>
    <!--Template that defines the memberships object -->
    <xsl:template name="generateMemberships">
        <xsl:param name="loyaltyNumber"></xsl:param>
        <xsl:param name="programCode"></xsl:param>
        <xsl:param name="levelCode"></xsl:param>
        <xsl:param name="expirationDateDay"></xsl:param>
        <xsl:param name="expirationDateMonth"></xsl:param>
        <xsl:param name="expirationDateYear"></xsl:param>
        <xsl:if test="$loyaltyNumber != ''or $programCode !='' or $levelCode !=''">
            <map xmlns ="http://www.w3.org/2005/xpath-functions">
                <xsl:if test="$loyaltyNumber != ''">
                    <string key="loyaltyNumber" xmlns="http://www.w3.org/2005/xpath-functions">
                        <xsl:value-of select="$loyaltyNumber"></xsl:value-of>
                    </string>
                </xsl:if>
                <xsl:if test="$programCode != ''">
                    <string key="programCode" xmlns="http://www.w3.org/2005/xpath-functions">
                        <xsl:value-of select="$programCode"></xsl:value-of>
                    </string>
                </xsl:if>
                <xsl:if test="$levelCode != ''">
                    <string key="levelCode" xmlns="http://www.w3.org/2005/xpath-functions">
                        <xsl:value-of select="$levelCode"></xsl:value-of>
                    </string>
                </xsl:if>
                <xsl:if test="$expirationDateDay != ''">
                    <string key="expirationDateDay" xmlns="http://www.w3.org/2005/xpath-functions">
                        <xsl:value-of select="$expirationDateDay"></xsl:value-of>
                    </string>
                </xsl:if>
                <xsl:if test="$expirationDateMonth != ''">
                    <string key="expirationDateMonth" xmlns="http://www.w3.org/2005/xpath-functions">
                        <xsl:value-of select="$expirationDateMonth"></xsl:value-of>
                    </string>
                </xsl:if>
                <xsl:if test="$expirationDateYear != ''">
                    <string key="expirationDateYear" xmlns="http://www.w3.org/2005/xpath-functions">
                        <xsl:value-of select="$expirationDateYear"></xsl:value-of>
                    </string>
                </xsl:if>
            </map>
        </xsl:if>
    </xsl:template>
    <!--Template that defines the postalAddressId object -->
    <xsl:template name="generatePostalAddressId">
        <xsl:param name="line1"></xsl:param>
        <xsl:param name="line2"></xsl:param>
        <xsl:param name="line3"></xsl:param>
        <xsl:param name="locality"></xsl:param>
        <xsl:param name="region"></xsl:param>
        <xsl:param name="country"></xsl:param>
        <xsl:param name="postalCode"></xsl:param>
        <xsl:if test="$line1 != ''or $line2 !='' or $line3 !='' or $locality !='' or $region !='' or $country !='' or $postalCode !='' ">
            <xsl:if test="$line1 != ''">
                <string key="line1" xmlns="http://www.w3.org/2005/xpath-functions">
                    <xsl:value-of select="$line1"></xsl:value-of>
                </string>
            </xsl:if>
            <xsl:if test="$line2 != ''">
                <string key="line2" xmlns="http://www.w3.org/2005/xpath-functions">
                    <xsl:value-of select="$line2"></xsl:value-of>
                </string>
            </xsl:if>
            <xsl:if test="$line3 != ''">
                <string key="line3" xmlns="http://www.w3.org/2005/xpath-functions">
                    <xsl:value-of select="$line3"></xsl:value-of>
                </string>
            </xsl:if>
            <xsl:if test="$locality != ''">
                <string key="locality" xmlns="http://www.w3.org/2005/xpath-functions">
                    <xsl:value-of select="$locality"></xsl:value-of>
                </string>
            </xsl:if>
            <xsl:if test="$region != ''">
                <string key="region" xmlns="http://www.w3.org/2005/xpath-functions">
                    <xsl:value-of select="$region"></xsl:value-of>
                </string>
            </xsl:if>
            <xsl:if test="$country != ''">
                <string key="country" xmlns="http://www.w3.org/2005/xpath-functions">
                    <xsl:value-of select="$country"></xsl:value-of>
                </string>
            </xsl:if>
            <xsl:if test="$postalCode != ''">
                <string key="postalCode" xmlns="http://www.w3.org/2005/xpath-functions">
                    <xsl:value-of select="$postalCode"></xsl:value-of>
                </string>
            </xsl:if>
        </xsl:if>
    </xsl:template>
    <!--Template that defines the validations object -->
    <xsl:template name="generateValidations">
        <xsl:param name="validationSource"></xsl:param>
        <xsl:param name="validationStatus"></xsl:param>
        <xsl:param name="validatedAt"></xsl:param>
        <xsl:param name="notes"></xsl:param>
        <xsl:if test="$validationSource != ''or $validationStatus !='' or $validatedAt !='' or $notes !=''">
            <map xmlns ="http://www.w3.org/2005/xpath-functions">
                <string key="validationSource" xmlns="http://www.w3.org/2005/xpath-functions">
                    <xsl:value-of select="$validationSource"></xsl:value-of>
                </string>
                <string key="validationStatus" xmlns="http://www.w3.org/2005/xpath-functions">
                    <xsl:value-of select="$validationStatus"></xsl:value-of>
                </string>
                <string key="validatedAt" xmlns="http://www.w3.org/2005/xpath-functions">
                    <xsl:value-of select="$validatedAt"></xsl:value-of>
                </string>
                <string key="notes" xmlns="http://www.w3.org/2005/xpath-functions">
                    <xsl:value-of select="$notes"></xsl:value-of>
                </string>
            </map>
        </xsl:if>
    </xsl:template>
    <!--Template that defines the subscriptions object -->
    <xsl:template name="generateSubscriptions">
        <xsl:param name="subscriptionStatus"></xsl:param>
        <xsl:param name="subscriptionSource"></xsl:param>
        <xsl:param name="recordedAt"></xsl:param>
        <xsl:param name="notes"></xsl:param>
        <xsl:if test="$subscriptionStatus != ''or $notes !=''">
            <map xmlns ="http://www.w3.org/2005/xpath-functions">
                <string key="subscriptionStatus" xmlns="http://www.w3.org/2005/xpath-functions">
                    <xsl:value-of select="$subscriptionStatus"></xsl:value-of>
                </string>
                <string key="subscriptionSource" xmlns="http://www.w3.org/2005/xpath-functions">
                    <xsl:value-of select="$subscriptionSource"></xsl:value-of>
                </string>
                <xsl:if test="$notes != ''">
                    <string key="notes" xmlns="http://www.w3.org/2005/xpath-functions">
                        <xsl:value-of select="$notes"></xsl:value-of>
                    </string>
                </xsl:if>
            </map>
        </xsl:if>
    </xsl:template>
    <!--Template that defines the emailAddressId object -->
    <xsl:template name="generateEmailAddressId">
        <xsl:param name="emailAddress"></xsl:param>
        <xsl:if test="$emailAddress != ''">
            <map key ="id" xmlns ="http://www.w3.org/2005/xpath-functions">
                <string key="emailAddress" xmlns="http://www.w3.org/2005/xpath-functions">
                    <xsl:value-of select="$emailAddress"></xsl:value-of>
                </string>
            </map>
        </xsl:if>
    </xsl:template>
    <!--Template that defines the phoneNumberId object -->
    <xsl:template name="generatePhoneNumberId">
        <xsl:param name="phoneNumber"></xsl:param>
        <xsl:if test="$phoneNumber != ''">
            <map key ="id" xmlns ="http://www.w3.org/2005/xpath-functions">
                <string key="phoneNumber" xmlns="http://www.w3.org/2005/xpath-functions">
                    <xsl:value-of select="$phoneNumber"></xsl:value-of>
                </string>
            </map>
        </xsl:if>
    </xsl:template>
    <!--Template that splits a given date to year, month and day, doesn't take in consideration timezone-->
    <xsl:template name="splitDate">
        <xsl:param name="value"/>
        <xsl:param name="key"/>
        <xsl:if test="$value != ''">
            <map key="{$key}" xmlns="http://www.w3.org/2005/xpath-functions">
                <string key="year">
                    <xsl:value-of select="substring($value,1,4)"/>
                </string>
                <string key="month">
                    <xsl:value-of select="substring($value,6,2)"/>
                </string>
                <string key="day">
                    <xsl:value-of select="substring($value,9,2)"/>
                </string>
            </map>
        </xsl:if>
    </xsl:template>
    <xsl:template name="last-characters">
        <xsl:param name="text"/>
        <xsl:param name="count"/>
        <xsl:value-of select="substring($text, string-length($text) - $count + 1, $count)"/>
    </xsl:template>
    <!--Template that formats a datetime according to the timezone -->
    <xsl:template name="formatDateToTimezone">
        <xsl:param name="inputDate"/>
        <xsl:if test="$inputDate">
            <xsl:variable name="ztime">
                <xsl:value-of
                select="format-dateTime(xs:dateTime($inputDate), '[Y0001]-[M01]-[D01]T[H01]:[m01]:[s].[f001]Z')"
                />
            </xsl:variable>
            <xsl:value-of
                select="format-dateTime($ztime, '[Y0001]-[M01]-[D01]T[H01]:[m01]:[s].[f001][Z]', 'en', (), $timeZone)"
            />
        </xsl:if>
    </xsl:template>
    <!--Template that checks if number is null or not, and transforms it to double if not null-->
    <xsl:template name="notNullNumber">
        <xsl:param name="value"/>
        <xsl:param name="key"/>
        <xsl:if test="$value != ''">
            <xsl:if test="$value castable as xs:double">
                <number key="{$key}" xmlns="http://www.w3.org/2005/xpath-functions">
                    <xsl:value-of select="$value"/>
                </number>
            </xsl:if>
        </xsl:if>
    </xsl:template>
    <!--Template that checks if string is empty or not, and applies transformation only if not empty-->
    <xsl:template name="notEmptyString">
        <xsl:param name="value"/>
        <xsl:param name="key"/>
        <xsl:if test="$value != ''">
            <xsl:if test="normalize-space($value) != ''">
                <string key="{$key}" xmlns="http://www.w3.org/2005/xpath-functions">
                    <xsl:value-of select="$value"/>
                </string>
            </xsl:if>
        </xsl:if>
    </xsl:template>
    <!--Template that checks if date is empty or not, and applies transformation only if not empty-->
    <xsl:template name="notEmptyDate">
        <xsl:param name="value"/>
        <xsl:param name="key"/>
        <xsl:if test="normalize-space($value) != ''">
            <string key="{$key}" xmlns="http://www.w3.org/2005/xpath-functions">
                <xsl:call-template name="formatDateToTimezone">
                    <xsl:with-param name="inputDate" select="normalize-space($value)"/>
                </xsl:call-template>
            </string>
        </xsl:if>
    </xsl:template>
    <!--Template that checks if parameter is empty, and sets a default if it's empty-->
    <xsl:template name="notEmptyStringWithDefaultValue">
        <xsl:param name="key"/>
        <xsl:param name="value"/>
        <xsl:param name="defaultValue"/>
        <xsl:choose>
            <xsl:when test="normalize-space($value) != ''">
                <string key="{$key}" xmlns="http://www.w3.org/2005/xpath-functions">
                    <xsl:value-of select="$value"/>
                </string>
            </xsl:when>
            <xsl:otherwise>
                <xsl:if test="normalize-space($defaultValue) != ''">
                    <string key="{$key}" xmlns="http://www.w3.org/2005/xpath-functions">
                        <xsl:value-of select="$defaultValue"/>
                    </string>
                </xsl:if>
            </xsl:otherwise>
        </xsl:choose>
    </xsl:template>
    <!--Template that builds UDF's-->
    <xsl:template name="udfBuilder">
        <xsl:param name="name"></xsl:param>
        <xsl:param name="value"></xsl:param>
        <xsl:variable name="normalizedValue">
            <xsl:value-of select="$value"></xsl:value-of>
        </xsl:variable>
        <xsl:if test="$normalizedValue != ''">
            <map xmlns="http://www.w3.org/2005/xpath-functions">
                <string key="name" xmlns="http://www.w3.org/2005/xpath-functions">
                    <xsl:value-of select="$name"></xsl:value-of>
                </string>
                <string key="value" xmlns="http://www.w3.org/2005/xpath-functions">
                    <xsl:value-of select="$value"></xsl:value-of>
                </string>
            </map>
        </xsl:if>
    </xsl:template>
    <!--    Template to generate a comma separate list-->
    <xsl:template name="commaSeparateString">
        <xsl:param name="path"></xsl:param>
        <xsl:for-each select="$path">
            <xsl:value-of select="."></xsl:value-of>
            <xsl:if test="position()!=last()">
                <xsl:text>, </xsl:text>
            </xsl:if>
        </xsl:for-each>
    </xsl:template>
    <xsl:function name="fcn:get8601DateTimeZone">
        <xsl:param name="dateTime"></xsl:param>
        <xsl:choose>
            <xsl:when test="$dateTime !=''">
                <xsl:variable name="date" select="fn:substring($dateTime, 1, 10)"></xsl:variable>
                <xsl:variable name="rawTime" select="fn:substring($dateTime, 12, 8)"></xsl:variable>
                <xsl:variable name="time">
                    <xsl:choose>
                        <xsl:when test="$rawTime != ''">
                            <xsl:value-of select="$rawTime"></xsl:value-of>
                        </xsl:when>
                        <xsl:otherwise>00:00:00</xsl:otherwise>
                    </xsl:choose>
                </xsl:variable>
                <xsl:variable name="rawMillisecond"
                    select="fn:substring(fn:substring-after($dateTime, '.'),1,3)"></xsl:variable>
                <xsl:variable name="millisecond">
                    <xsl:choose>
                        <xsl:when test="$rawMillisecond != ''">
                            <xsl:value-of select="$rawMillisecond"></xsl:value-of>
                        </xsl:when>
                        <xsl:otherwise>000</xsl:otherwise>
                    </xsl:choose>
                </xsl:variable>
                <xsl:variable name="rawOffsetDelimeter">
                    <xsl:choose>
                        <xsl:when test="fn:contains(fn:substring($dateTime,12,18), '-')"
                            >-</xsl:when>
                        <xsl:when test="fn:contains(fn:substring($dateTime,12,18), '+')"
                            >+</xsl:when>
                        <xsl:otherwise>Z</xsl:otherwise>
                    </xsl:choose>
                </xsl:variable>
                <xsl:variable name="rawOffset"
                    select="fn:substring-after(fn:substring($dateTime,12,18),$rawOffsetDelimeter)"></xsl:variable>
                <xsl:variable name="offset">
                    <xsl:choose>
                        <xsl:when test="fn:contains($rawOffset,':') or $rawOffset = ''">
                            <xsl:value-of select="$rawOffset"></xsl:value-of>
                        </xsl:when>
                        <xsl:otherwise>
                            <xsl:value-of
                                select="fn:concat(fn:concat(fn:substring($rawOffset,1,2),':'),fn:substring($rawOffset,3,2))"
                                ></xsl:value-of>
                        </xsl:otherwise>
                    </xsl:choose>
                </xsl:variable>
                <xsl:variable name="rawDateTime"
                    select="fn:concat(fn:concat(fn:concat(fn:concat($date,'T'),$time),$rawOffsetDelimeter),$offset)"></xsl:variable>
                <xsl:variable name="convertedDateTime"
                    select="format-dateTime(fn:adjust-dateTime-to-timezone(xs:dateTime($rawDateTime) ,xs:dayTimeDuration('PT0H')),'[Y0001]-[M01]-[D01]T[H01]:[m01]:[s]')"></xsl:variable>
                <xsl:variable name="convertedMillisecond"
                    select="fn:concat(fn:concat(fn:concat($convertedDateTime,'.'),$millisecond),'Z')"></xsl:variable>
                <xsl:value-of select="$convertedMillisecond"></xsl:value-of>
            </xsl:when>
            <xsl:otherwise></xsl:otherwise>
        </xsl:choose>
    </xsl:function>
    <xsl:function name="fcn:transformSubscriptionStatus">
        <xsl:param name="subscriptionStatus"></xsl:param>
        <xsl:choose>
            <xsl:when test="$subscriptionStatus = 'false'">
                <xsl:value-of select="'CONTACT_METHOD_SUBSCRIPTION_STATUS_EXPLICIT_CONSENT'"></xsl:value-of>
            </xsl:when>
            <xsl:when test="$subscriptionStatus = ''">
                <xsl:value-of select="'CONTACT_METHOD_SUBSCRIPTION_STATUS_UNSPECIFIED'"></xsl:value-of>
            </xsl:when>
            <xsl:otherwise>CONTACT_METHOD_SUBSCRIPTION_STATUS_UNSUBSCRIBED</xsl:otherwise>
        </xsl:choose>
    </xsl:function>
    <xsl:function name="fcn:getPhoneType">
        <xsl:param name="phoneType"></xsl:param>
        <xsl:choose>
            <xsl:when test="upper-case($phoneType) = 'MOBILE'">
                <xsl:value-of select="'PROFILE_PHONE_NUMBER_LOCATION_TYPE_MOBILE'"></xsl:value-of>
            </xsl:when>
            <xsl:when test="upper-case($phoneType) = 'HOME'">
                <xsl:value-of select="'PROFILE_PHONE_NUMBER_LOCATION_TYPE_HOME'"></xsl:value-of>
            </xsl:when>
            <xsl:when test="upper-case($phoneType) = 'WORK'">
                <xsl:value-of select="'PROFILE_PHONE_NUMBER_LOCATION_TYPE_BUSINESS'"></xsl:value-of>
            </xsl:when>
            <xsl:otherwise>PROFILE_PHONE_NUMBER_LOCATION_TYPE_UNSPECIFIED</xsl:otherwise>
        </xsl:choose>
    </xsl:function>
</xsl:transform>