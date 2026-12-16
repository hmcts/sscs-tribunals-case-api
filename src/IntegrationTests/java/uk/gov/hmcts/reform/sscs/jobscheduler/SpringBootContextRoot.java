package uk.gov.hmcts.reform.sscs.jobscheduler;

import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Import;
import uk.gov.hmcts.reform.document.DocumentManagementClientAutoConfiguration;
import uk.gov.hmcts.reform.sendletter.SendLetterAutoConfiguration;
import uk.gov.hmcts.reform.sendletter.api.config.RetryConfig;
import uk.gov.hmcts.reform.sscs.jobscheduler.config.QuartzConfiguration;

@SpringBootApplication(exclude = {SendLetterAutoConfiguration.class, RetryConfig.class, DocumentManagementClientAutoConfiguration.class})
@ComponentScan(basePackageClasses = SpringBootContextRoot.class, lazyInit = true)
@Import(QuartzConfiguration.class)
public class SpringBootContextRoot {
    // used as the root configuration for the test spring boot context
}
