package uk.gov.hmcts.reform.sscs.docassembly;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import uk.gov.hmcts.reform.docassembly.DocAssemblyClient;
import uk.gov.hmcts.reform.docassembly.domain.DocAssemblyRequest;
import uk.gov.hmcts.reform.docassembly.domain.DocAssemblyResponse;
import uk.gov.hmcts.reform.sscs.ccd.config.CcdRequestDetails;
import uk.gov.hmcts.reform.sscs.idam.IdamService;
import uk.gov.hmcts.reform.sscs.idam.IdamTokens;
import uk.gov.hmcts.reform.sscs.model.docassembly.GenerateFileParams;

@Service
@Slf4j
public class GenerateFile {

    private final DocAssemblyClient docAssemblyClient;

    private final IdamService idamService;

    private final CcdRequestDetails ccdRequestDetails;

    private final boolean secureDocGenerationEnabled;

    @Autowired
    public GenerateFile(DocAssemblyClient docAssemblyClient,
                        IdamService idamService,
                        CcdRequestDetails ccdRequestDetails,
                        @Value("${feature.secure-doc-generation.enabled:false}") boolean secureDocGenerationEnabled) {
        this.docAssemblyClient = docAssemblyClient;
        this.idamService = idamService;
        this.ccdRequestDetails = ccdRequestDetails;
        this.secureDocGenerationEnabled = secureDocGenerationEnabled;
    }

    public String assemble(GenerateFileParams params) {
        IdamTokens idamTokens = idamService.getIdamTokens();

        DocAssemblyRequest docAssemblyRequest = DocAssemblyRequest.builder()
                .templateId(params.getTemplateId())
                .outputType(params.getOutputType())
                .formPayload(params.getFormPayload())
                .secureDocStoreEnabled(secureDocGenerationEnabled)
                .caseTypeId(ccdRequestDetails.getCaseTypeId())
                .jurisdictionId(ccdRequestDetails.getJurisdictionId())
                //renditionOutputLocation(params.getRenditionOutputLocation()) // currently missing. Needed this to replace the dm store file.
                .build();

        DocAssemblyResponse docAssemblyResponse = docAssemblyClient.generateOrder(
                params.getUserAuthentication(),
                idamTokens.getServiceAuthorization(),
                docAssemblyRequest
        );

        return docAssemblyResponse.getRenditionOutputLocation();
    }
}
