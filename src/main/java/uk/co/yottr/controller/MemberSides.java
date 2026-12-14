package uk.co.yottr.controller;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;
import uk.co.yottr.model.Sides;
import uk.co.yottr.repository.UserRepository;

import java.io.IOException;
import java.security.Principal;

/**
 * What the signed-in member is on Yottr as, so the pages show them only what's relevant: owners' things (My
 * Listings, Add a boat, Find crew) to owners, and crew's (Saved, Crewing, asking to join a crew) to crew. It goes to
 * the pages as the request attribute "sides", a Sides, absent when no one is signed in; as a request attribute, like
 * MenuItem's, it leaves the controllers' models alone. It's looked up on each page, so a change in My Details
 * shows at once.
 * <p>
 * It also refuses the pages and actions marked ForCrew or ForOwners to members who aren't on that side. A page is
 * refused by sending them to My Details, which says what to tick; anything else is refused as forbidden.
 */
@Component
public class MemberSides implements HandlerInterceptor {

    static final String REQUEST_ATTRIBUTE = "sides";

    private final UserRepository userRepository;

    public MemberSides(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws IOException {
        final Principal principal = request.getUserPrincipal();
        final Sides sides = principal == null ? null : userRepository.findSides(principal.getName());
        if (sides != null) {
            request.setAttribute(REQUEST_ATTRIBUTE, sides);
        }

        if (!(handler instanceof HandlerMethod method)) {
            return true;
        }
        if (method.hasMethodAnnotation(ForCrew.class) && (sides == null || !sides.crew())) {
            return refuse("forCrew", request, response);
        }
        if (method.hasMethodAnnotation(ForOwners.class) && (sides == null || !sides.owner())) {
            return refuse("forOwners", request, response);
        }
        return true;
    }

    private static boolean refuse(String reason, HttpServletRequest request, HttpServletResponse response) throws IOException {
        if ("GET".equals(request.getMethod())) {
            response.sendRedirect(request.getContextPath() + "/s/myDetails?" + reason + "#sides");
        } else {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
        }
        return false;
    }
}
