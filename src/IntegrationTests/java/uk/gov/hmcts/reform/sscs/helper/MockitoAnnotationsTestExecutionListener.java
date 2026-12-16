package uk.gov.hmcts.reform.sscs.helper;

import java.lang.annotation.Annotation;
import java.util.Arrays;
import org.mockito.MockitoAnnotations;
import org.springframework.test.context.TestContext;
import org.springframework.test.context.support.AbstractTestExecutionListener;
import org.springframework.test.context.support.DependencyInjectionTestExecutionListener;
import org.springframework.util.ReflectionUtils;

public class MockitoAnnotationsTestExecutionListener extends AbstractTestExecutionListener {

    private static final String MOCKS_ATTRIBUTE = MockitoAnnotationsTestExecutionListener.class.getName() + ".mocks";

    @Override
    public int getOrder() {
        return 1950;
    }

    @Override
    public void prepareTestInstance(final TestContext testContext) throws Exception {
        closeMocks(testContext);
        initMocks(testContext);
    }

    @Override
    public void beforeTestMethod(final TestContext testContext) throws Exception {
        if (Boolean.TRUE.equals(
            testContext.getAttribute(DependencyInjectionTestExecutionListener.REINJECT_DEPENDENCIES_ATTRIBUTE))) {
            closeMocks(testContext);
            initMocks(testContext);
        }
    }

    @Override
    public void afterTestClass(final TestContext testContext) throws Exception {
        closeMocks(testContext);
    }

    private void initMocks(final TestContext testContext) {
        if (hasMockitoAnnotations(testContext.getTestClass())) {
            testContext.setAttribute(MOCKS_ATTRIBUTE, MockitoAnnotations.openMocks(testContext.getTestInstance()));
        }
    }

    private void closeMocks(final TestContext testContext) throws Exception {
        final Object mocks = testContext.getAttribute(MOCKS_ATTRIBUTE);
        if (mocks instanceof AutoCloseable closeable) {
            closeable.close();
        }
    }

    private boolean hasMockitoAnnotations(final Class<?> testClass) {
        final boolean[] found = {false};
        ReflectionUtils.doWithFields(testClass, field -> {
            if (Arrays.stream(field.getDeclaredAnnotations())
                .map(Annotation::annotationType)
                .anyMatch(type -> type.getName().startsWith("org.mockito"))) {
                found[0] = true;
            }
        });
        return found[0];
    }
}
