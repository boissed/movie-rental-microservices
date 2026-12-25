package com.example.common.config.pagination;

import com.example.common.config.properties.PaginationProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.core.MethodParameter;
import org.springframework.data.domain.Pageable;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.context.request.ServletWebRequest;

import java.lang.reflect.Method;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ValidatingPageableResolverTest {

    @Mock
    private PaginationProperties paginationProperties;

    private MethodParameter methodParameter;
    private ValidatingPageableResolver resolver;

    // Dummy method used to create a real MethodParameter instance
    public void dummyMethod(Pageable pageable) {}

    @BeforeEach
    void setUp() throws NoSuchMethodException {
        lenient().when(paginationProperties.getMinPageSize()).thenReturn(1);
        lenient().when(paginationProperties.getMaxPageSize()).thenReturn(100);
        lenient().when(paginationProperties.getDefaultPageSize()).thenReturn(20);

        resolver = new ValidatingPageableResolver(paginationProperties);
        resolver.setOneIndexedParameters(true);

        Method method = ValidatingPageableResolverTest.class.getMethod("dummyMethod", Pageable.class);
        methodParameter = new MethodParameter(method, 0);
    }

    @Test
    void resolveArgument_WithValidParameters_ReturnsPageable() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setParameter("page", "1");
        request.setParameter("size", "20");
        NativeWebRequest webRequest = new ServletWebRequest(request);

        Pageable pageable = resolver.resolveArgument(methodParameter, null, webRequest, null);

        assertNotNull(pageable);
        assertEquals(0, pageable.getPageNumber()); // 0-based internally
        assertEquals(20, pageable.getPageSize());
    }

    @Test
    void resolveArgument_WithPageBelowOne_ThrowsIllegalArgumentException() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setParameter("page", "0");
        NativeWebRequest webRequest = new ServletWebRequest(request);

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> resolver.resolveArgument(methodParameter, null, webRequest, null)
        );

        assertTrue(exception.getMessage().contains("Page must be at least 1"));
    }

    @Test
    void resolveArgument_WithSizeBelowMin_ThrowsIllegalArgumentException() {
        when(paginationProperties.getMinPageSize()).thenReturn(1);

        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setParameter("page", "1");
        request.setParameter("size", "0");
        NativeWebRequest webRequest = new ServletWebRequest(request);

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> resolver.resolveArgument(methodParameter, null, webRequest, null)
        );

        assertTrue(exception.getMessage().contains("Size must be at least"));
    }

    @Test
    void resolveArgument_WithSizeAboveMax_ThrowsIllegalArgumentException() {
        when(paginationProperties.getMinPageSize()).thenReturn(1);
        when(paginationProperties.getMaxPageSize()).thenReturn(100);

        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setParameter("page", "1");
        request.setParameter("size", "101");
        NativeWebRequest webRequest = new ServletWebRequest(request);

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> resolver.resolveArgument(methodParameter, null, webRequest, null)
        );

        assertTrue(exception.getMessage().contains("Size must not exceed"));
    }

    @Test
    void resolveArgument_WithNonNumericPage_ThrowsIllegalArgumentException() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setParameter("page", "abc");
        NativeWebRequest webRequest = new ServletWebRequest(request);

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> resolver.resolveArgument(methodParameter, null, webRequest, null)
        );

        assertTrue(exception.getMessage().contains("Page must be a valid number"));
    }

    @Test
    void resolveArgument_WithNonNumericSize_ThrowsIllegalArgumentException() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setParameter("page", "1");
        request.setParameter("size", "xyz");
        NativeWebRequest webRequest = new ServletWebRequest(request);

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> resolver.resolveArgument(methodParameter, null, webRequest, null)
        );

        assertTrue(exception.getMessage().contains("Size must be a valid number"));
    }
}