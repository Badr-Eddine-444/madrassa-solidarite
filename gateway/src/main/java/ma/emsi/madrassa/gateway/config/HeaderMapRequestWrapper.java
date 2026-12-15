package ma.emsi.madrassa.gateway.config;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;

import java.util.Collections;
import java.util.Enumeration;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

public class HeaderMapRequestWrapper extends HttpServletRequestWrapper {

    private final Set<String> blockedHeaders;
    private final Map<String, String> customHeaders;

    public HeaderMapRequestWrapper(
            HttpServletRequest request,
            Set<String> blockedHeaders,
            Map<String, String> customHeaders
    ) {
        super(request);
        this.blockedHeaders = new java.util.TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        this.blockedHeaders.addAll(blockedHeaders);
        this.customHeaders = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        this.customHeaders.putAll(customHeaders);
    }

    @Override
    public String getHeader(String name) {
        if (customHeaders.containsKey(name)) {
            return customHeaders.get(name);
        }
        if (blockedHeaders.contains(name)) {
            return null;
        }
        return super.getHeader(name);
    }

    @Override
    public Enumeration<String> getHeaders(String name) {
        if (customHeaders.containsKey(name)) {
            return Collections.enumeration(List.of(customHeaders.get(name)));
        }
        if (blockedHeaders.contains(name)) {
            return Collections.emptyEnumeration();
        }
        return super.getHeaders(name);
    }

    @Override
    public Enumeration<String> getHeaderNames() {
        Set<String> names = new LinkedHashSet<>();
        Enumeration<String> originalNames = super.getHeaderNames();
        while (originalNames.hasMoreElements()) {
            String headerName = originalNames.nextElement();
            if (!blockedHeaders.contains(headerName) && !customHeaders.containsKey(headerName)) {
                names.add(headerName);
            }
        }
        names.addAll(customHeaders.keySet());
        return Collections.enumeration(names);
    }
}
