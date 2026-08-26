package com.example.filmservice.config;

import java.lang.reflect.Method;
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

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.lenient;

@ExtendWith(MockitoExtension.class)
class ValidatingPageableResolverTest {

    @Mock
    private PaginationConfig paginationConfig;

    private MethodParameter methodParameter;
    private ValidatingPageableResolver resolver;

    // Dummy method used to create a real MethodParameter instance
    public void dummyMethod(Pageable pageable) {}

    @BeforeEach
    void setUp() throws NoSuchMethodException {
        // Use lenient() so individual tests aren't penalized if they don't invoke every getter
        lenient().when(paginationConfig.getMinPageSize()).thenReturn(1);
        lenient().when(paginationConfig.getMaxPageSize()).thenReturn(100);
        lenient().when(paginationConfig.getDefaultPageSize()).thenReturn(20);

        resolver = new ValidatingPageableResolver(paginationConfig);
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
        when(paginationConfig.getMinPageSize()).thenReturn(1);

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
        when(paginationConfig.getMinPageSize()).thenReturn(1);
        when(paginationConfig.getMaxPageSize()).thenReturn(100);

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
}
