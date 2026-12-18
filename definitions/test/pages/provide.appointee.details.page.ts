import { Page } from '@playwright/test';
import { WebAction } from '../common/web.action';

let webAction: WebAction;

export class ProvideAppointeeDetailsPage {
  readonly page: Page;

  constructor(page: Page) {
    this.page = page;
    webAction = new WebAction(this.page);
  }

  async verifyPageContent(heading: string) {
    await webAction.verifyPageLabel('h1.govuk-heading-l', heading); //Page heading
    await webAction.isButtonClickable('Cancel');
  }

  async verifyDropDownElementNotVisble(labelText: string): Promise<void> {
    await this.page.locator('#next-step').click();

    // Check if the labelText is visible in the expanded dropdown
    const isLabelVisible = await this.page
      .locator(`text=${labelText}`)
      .isVisible();

    if (isLabelVisible) {
      throw new Error(
        `Label text "${labelText}" is visible in the dropdown options.`
      );
    }
  }

  async verifyAndPopulateAppointeeDetailsPage(appointeeData) {
    await webAction.verifyPageLabel(
      "//h2[.='Appointee details']",
      appointeeData.appointeeDetailsSectionHeading
    );
    await webAction.verifyPageLabel(
      "//h2[.='Identity']",
      appointeeData.identitySectionHeading
    );
    await webAction.verifyPageLabel(
      "//h2[.='Address Details']",
      appointeeData.addressDetailsSectionHeading
    );
    await webAction.verifyPageLabel(
      "//h2[.='Contact Details']",
      appointeeData.contactDetailsSectionHeading
    );

    await webAction.verifyPageLabel(
      "[for='appeal_appellant_appointee_name_title']",
      appointeeData.titleTextFieldLabel
    );
    await webAction.verifyPageLabel(
      "[for='appeal_appellant_appointee_name_firstName']",
      appointeeData.firstNameTextFieldLabel
    );
    await webAction.verifyPageLabel(
      "[for='appeal_appellant_appointee_name_lastName']",
      appointeeData.lastNameTextFieldLabel
    );
    await webAction.verifyPageLabel(
      '#appeal_appellant_appointee_identity_identity legend.govuk-fieldset__legend',
      appointeeData.dateOfBirthTextFieldLabel
    );
    await webAction.verifyPageLabel(
      "[for='appeal_appellant_appointee_identity_nino']",
      appointeeData.nationalInsuranceNumberTextFieldLabel
    );
    await webAction.verifyPageLabel(
      "[for='appeal_appellant_appointee_address_line1']",
      appointeeData.addressLine1TextFieldLabel
    );
    await webAction.verifyPageLabel(
      "[for='appeal_appellant_appointee_address_line2']",
      appointeeData.addressLine2TextFieldLabel
    );
    await webAction.verifyPageLabel(
      "[for='appeal_appellant_appointee_address_town']",
      appointeeData.townTextFieldLabel
    );
    await webAction.verifyPageLabel(
      "[for='appeal_appellant_appointee_address_county']",
      appointeeData.countyTextFieldLabel
    );
    await webAction.verifyPageLabel(
      "[for='appeal_appellant_appointee_address_postcode']",
      appointeeData.postcodeTextFieldLabel
    );

    await webAction.verifyPageLabel(
      "[for='appeal_appellant_appointee_contact_phone']",
      appointeeData.contactNumberTextFieldLabel
    );
    await webAction.verifyPageLabel(
      "[for='appeal_appellant_appointee_contact_mobile']",
      appointeeData.mobileNumberTextFieldLabel
    );
    await webAction.verifyPageLabel(
      "[for='appeal_appellant_appointee_contact_email']",
      appointeeData.contactEmailTextFieldLabel
    );

    await webAction.inputField(
      '#appeal_appellant_appointee_name_title',
      appointeeData.nameTitleValue
    );
    await webAction.inputField(
      '#appeal_appellant_appointee_name_firstName',
      appointeeData.firstNameValue
    );
    await webAction.inputField(
      '#appeal_appellant_appointee_name_lastName',
      appointeeData.lastNameValue
    );
    await webAction.inputField(
      '#appeal_appellant_appointee_identity_identity #dob-day',
      appointeeData.dobDayValue
    );
    await webAction.inputField(
      '#appeal_appellant_appointee_identity_identity #dob-month',
      appointeeData.dobMonthValue
    );
    await webAction.inputField(
      '#appeal_appellant_appointee_identity_identity #dob-year',
      appointeeData.dobYearValue
    );
    await webAction.inputField(
      '#appeal_appellant_appointee_identity_nino',
      appointeeData.ninoValue
    );

    await webAction.inputField(
      '#appeal_appellant_appointee_address_line1',
      appointeeData.streetAddressValue1
    );
    await webAction.inputField(
      '#appeal_appellant_appointee_address_line2',
      appointeeData.streetAddressValue2
    );
    await webAction.inputField(
      '#appeal_appellant_appointee_address_town',
      appointeeData.townValue
    );
    await webAction.inputField(
      '#appeal_appellant_appointee_address_county',
      appointeeData.countyValue
    );
    await webAction.inputField(
      '#appeal_appellant_appointee_address_postcode',
      appointeeData.postcodeValue
    );
    await webAction.inputField(
      '#appeal_appellant_appointee_contact_phone',
      appointeeData.phoneValue
    );
    await webAction.inputField(
      '#appeal_appellant_appointee_contact_mobile',
      appointeeData.mobileValue
    );
    await webAction.inputField(
      '#appeal_appellant_appointee_contact_email',
      appointeeData.emailValue
    );
  }

  async chooseAssistOption(optionVal: string): Promise<void> {
    await webAction.clickElementById(
      `#appeal_appellant_isAppointee_${optionVal}`
    );
  }

  async continueSubmission(): Promise<void> {
    await webAction.clickButton('Continue');
  }
}
