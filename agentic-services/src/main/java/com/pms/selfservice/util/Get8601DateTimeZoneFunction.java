package com.pms.selfservice.util;

import net.sf.saxon.expr.XPathContext;
import net.sf.saxon.lib.ExtensionFunctionCall;
import net.sf.saxon.lib.ExtensionFunctionDefinition;
import net.sf.saxon.om.Item;
import net.sf.saxon.om.Sequence;
import net.sf.saxon.om.StructuredQName;
import net.sf.saxon.trans.XPathException;
import net.sf.saxon.value.SequenceType;
import net.sf.saxon.value.StringValue;

/**
 * Local stub for the production {@code fcn:get8601DateTimeZone()} extension function.
 *
 * <p>In the production Revinate/JOLT pipeline this function is registered as a Java extension
 * and performs full timezone conversion (typically to UTC).  For local/test runs we register
 * this lightweight stub so that XSLT 3.0 stylesheets that call the function compile and execute
 * without errors.  The stub normalises any ISO 8601 datetime string to UTC by appending
 * {@code .000Z} when no timezone is already present.</p>
 *
 * <p>Uses the lower-level {@link ExtensionFunctionDefinition} API (rather than the S9
 * {@code ExtensionFunction} interface) to avoid dependency on
 * {@code OccurrenceIndicator} constants whose names vary across Saxon HE minor versions.
 * {@link SequenceType#OPTIONAL_STRING} is a stable predefined constant available in all
 * Saxon HE 9.x–12.x releases.  The argument is declared optional (zero-or-one) so that
 * callers whose XPath node-expression returns an empty sequence (missing JSON field) are
 * accepted; the function returns an empty string in that case, which is safe for
 * downstream {@code != ''} guards.</p>
 *
 * <p>Registered in {@link com.pms.selfservice.service.XsltTransformService} via
 * {@code processor.getUnderlyingConfiguration().registerExtensionFunction(...)}.</p>
 */
public class Get8601DateTimeZoneFunction extends ExtensionFunctionDefinition {

    private static final String FCN_NAMESPACE = "http://www.revinate.com/2018/local-functions";
    private static final String LOCAL_NAME    = "get8601DateTimeZone";

    @Override
    public StructuredQName getFunctionQName() {
        return new StructuredQName("fcn", FCN_NAMESPACE, LOCAL_NAME);
    }

    @Override
    public SequenceType[] getArgumentTypes() {
        return new SequenceType[]{ SequenceType.OPTIONAL_STRING };
    }

    @Override
    public SequenceType getResultType(SequenceType[] suppliedArgumentTypes) {
        return SequenceType.OPTIONAL_STRING;
    }

    @Override
    public ExtensionFunctionCall makeCallExpression() {
        return new ExtensionFunctionCall() {
            @Override
            public Sequence call(XPathContext context, Sequence[] arguments) throws XPathException {
                Item item = arguments[0].head();
                if (item == null) {
                    return StringValue.makeStringValue("");
                }
                return StringValue.makeStringValue(normaliseToUtc(item.getStringValue()));
            }
        };
    }

    /**
     * Normalises an ISO 8601 datetime string to UTC format with milliseconds.
     * Examples:
     * <ul>
     *   <li>"2025-08-11T09:41:16"        → "2025-08-11T09:41:16.000Z"</li>
     *   <li>"2025-08-11T09:41:16.007Z"   → "2025-08-11T09:41:16.007Z" (unchanged)</li>
     *   <li>"2025-08-11T09:41:16+01:00"  → "2025-08-11T09:41:16.000Z" (offset stripped)</li>
     * </ul>
     */
    static String normaliseToUtc(String dt) {
        if (dt == null || dt.isBlank()) return "";
        dt = dt.trim();

        if (dt.endsWith("Z")) {
            if (dt.matches("\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}:\\d{2}\\.\\d+Z")) return dt;
            if (dt.length() == 20) return dt.substring(0, 19) + ".000Z";
            return dt;
        }

        if (dt.matches("\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}:\\d{2}")) return dt + ".000Z";
        if (dt.matches("\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}:\\d{2}\\.\\d+")) return dt + "Z";
        if (dt.matches("\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}:\\d{2}[+-].*")) return dt.substring(0, 19) + ".000Z";

        return dt;
    }
}
