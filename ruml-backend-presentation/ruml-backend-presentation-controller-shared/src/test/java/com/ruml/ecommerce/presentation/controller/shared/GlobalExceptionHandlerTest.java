package com.ruml.ecommerce.presentation.controller.shared;

import com.ruml.ecommerce.core.shared.exception.DomainException;
import java.lang.reflect.Method;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.core.MethodParameter;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.validation.BeanPropertyBindingResult;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.context.request.ServletWebRequest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GlobalExceptionHandlerTest {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    @SuppressWarnings("unused")
    private void dummyTarget(String input) {}

    @Test
    void testHandleDomainException() {
        DomainException ex = new DomainException("TEST_CODE", "Test message");
        ProblemDetail result = handler.handleDomainException(ex);

        assertEquals(HttpStatus.BAD_REQUEST.value(), result.getStatus());
        assertEquals("Test message", result.getDetail());
        assertEquals("https://api.rumlscents.com/errors/TEST_CODE", result.getType().toString());

        assertEquals(HttpStatus.NOT_FOUND.value(),
                handler.handleDomainException(new DomainException("PERFUME_NOT_FOUND", "Missing")).getStatus());
        assertEquals(HttpStatus.NOT_FOUND.value(),
                handler.handleDomainException(new DomainException("ORDER_NOT_FOUND", "Missing")).getStatus());
        assertEquals(HttpStatus.FORBIDDEN.value(),
                handler.handleDomainException(new DomainException("FORBIDDEN", "Denied")).getStatus());
        assertEquals(HttpStatus.UNAUTHORIZED.value(),
                handler.handleDomainException(new DomainException("UNAUTHORIZED", "Auth required")).getStatus());
        assertEquals(HttpStatus.UNAUTHORIZED.value(),
                handler.handleDomainException(new DomainException("INVALID_CREDENTIALS", "Bad creds")).getStatus());
        assertEquals(HttpStatus.CONFLICT.value(),
                handler.handleDomainException(new DomainException("OUT_OF_STOCK", "No stock")).getStatus());
        assertEquals(HttpStatus.CONFLICT.value(),
                handler.handleDomainException(new DomainException("CONFLICT", "Duplicate")).getStatus());
        assertEquals(HttpStatus.BAD_REQUEST.value(),
                handler.handleDomainException(new DomainException(null, "Null code")).getStatus());
    }

    @Test
    @SuppressWarnings("unchecked")
    void testHandleMethodArgumentNotValid() throws Exception {
        Method method = GlobalExceptionHandlerTest.class.getDeclaredMethod("dummyTarget", String.class);
        MethodParameter parameter = new MethodParameter(method, 0);
        BeanPropertyBindingResult bindingResult = new BeanPropertyBindingResult(new Object(), "loginRequest");
        bindingResult.addError(new FieldError("loginRequest", "email", "Email must be valid"));
        bindingResult.addError(new FieldError("loginRequest", "password", "Password is required"));

        MethodArgumentNotValidException ex = new MethodArgumentNotValidException(parameter, bindingResult);
        ResponseEntity<Object> response = handler.handleMethodArgumentNotValid(
                ex,
                new HttpHeaders(),
                HttpStatus.BAD_REQUEST,
                new ServletWebRequest(new MockHttpServletRequest()));

        assertNotNull(response);
        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        assertTrue(response.getBody() instanceof ProblemDetail);
        ProblemDetail detail = (ProblemDetail) response.getBody();
        assertEquals(HttpStatus.BAD_REQUEST.value(), detail.getStatus());
        assertEquals("Validation Failed", detail.getTitle());
        Map<String, String> errors = (Map<String, String>) detail.getProperties().get("errors");
        assertNotNull(errors);
        assertEquals("Email must be valid", errors.get("email"));
        assertEquals("Password is required", errors.get("password"));
    }

    @Test
    void testHandleAccessDeniedAndAuthenticationExceptions() {
        ProblemDetail forbidden = handler.handleAccessDeniedException(new AccessDeniedException("Denied"));
        assertEquals(HttpStatus.FORBIDDEN.value(), forbidden.getStatus());
        assertEquals("https://api.rumlscents.com/errors/forbidden", forbidden.getType().toString());

        ProblemDetail unauthorized = handler.handleAuthenticationException(new BadCredentialsException("Bad"));
        assertEquals(HttpStatus.UNAUTHORIZED.value(), unauthorized.getStatus());
        assertEquals("https://api.rumlscents.com/errors/unauthorized", unauthorized.getType().toString());
    }

    @Test
    void testHandleIllegalArgumentAndStateExceptions() {
        IllegalArgumentException argEx = new IllegalArgumentException("Invalid arg");
        ProblemDetail argResult = handler.handleIllegalArgumentException(argEx);
        assertEquals(HttpStatus.BAD_REQUEST.value(), argResult.getStatus());
        assertEquals("Invalid arg", argResult.getDetail());

        IllegalStateException stateEx = new IllegalStateException("Conflict state");
        ProblemDetail stateResult = handler.handleIllegalStateException(stateEx);
        assertEquals(HttpStatus.CONFLICT.value(), stateResult.getStatus());
        assertEquals("Conflict state", stateResult.getDetail());
    }

    @Test
    void testHandleGenericException() {
        Exception ex = new Exception("Secret internal error");
        ProblemDetail result = handler.handleGenericException(ex);

        assertEquals(HttpStatus.INTERNAL_SERVER_ERROR.value(), result.getStatus());
        assertEquals("An unexpected internal server error occurred.", result.getDetail());
    }
}
