package com.acadsight.backend.security;

import com.acadsight.backend.exception.ResourceNotFoundException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.HandlerMapping;

import java.util.Map;

/**
 * The school boundary. Every school-owned route is /api/schools/{schoolId}/..., and
 * services look up all other ids within that school, so accepting the path id only
 * when it equals the authenticated user's school isolates the whole API. Another
 * school and a nonexistent school are indistinguishable (404).
 */
@Component
public class TenantInterceptor implements HandlerInterceptor {

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        Object variables = request.getAttribute(HandlerMapping.URI_TEMPLATE_VARIABLES_ATTRIBUTE);
        if (variables instanceof Map<?, ?> map && map.get("schoolId") instanceof String value) {
            Long schoolId = parse(value);
            // a non-numeric id is rejected with 400 by argument conversion
            if (schoolId != null && !schoolId.equals(CurrentUser.require().getSchoolId())) {
                throw new ResourceNotFoundException("School not found with ID: " + schoolId);
            }
        }
        return true;
    }

    private Long parse(String value) {
        try {
            return Long.valueOf(value);
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
