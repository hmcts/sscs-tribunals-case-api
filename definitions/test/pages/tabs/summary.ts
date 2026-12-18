import { expect, Page } from '@playwright/test';
import { WebAction } from '../../common/web.action';
import dateUtilsComponent from '../../utils/DateUtilsComponent';
import logger from '../../utils/loggerUtil';
import { HomePage } from '../common/homePage';

let webAction: WebAction;
const currentDate: Date = new Date();
const currentMonth: number = currentDate.getMonth();

export class Summary {
  readonly page: Page;

  constructor(page: Page) {
    this.page = page;
    webAction = new WebAction(this.page);
  }

  async verifyPageContentByKeyValue(fieldLabel: string, fieldValue: string) {
    await expect(
      this.page.locator(
        `//div[normalize-space()="${fieldLabel}"]/../..//td[normalize-space()="${fieldValue}"]`
      )
    ).toBeVisible();
  }

  async verifyConfidentialityPageContentByKeyValue(fieldLabel: string, fieldValue: string) {
    await expect(
      this.page.locator(
        `//*[normalize-space()="${fieldLabel}"]/../..//td[normalize-space()="${fieldValue}"]`
      )
    ).toBeVisible();
  }

  async verifyPageContentByKeyValueDoesNotExist(
    fieldLabel: string,
    fieldValue: string
  ) {
    await expect(
      this.page.locator(
        `//*[normalize-space()="${fieldLabel}"]/../..//td[normalize-space()="${fieldValue}"]`
      )
    ).toHaveCount(0);
  }

  async verifyPageSectionByKeyValue(fieldLabel: string, fieldValue: string) {
    let text = await this.page.locator(`//*[normalize-space()="${fieldLabel}"]/..`).textContent();
    await expect(text).toContain(fieldValue);
  }
  
  async verifyFieldHiddenInPageContent(fieldLabel: string) {
    await expect(
      this.page.locator(`//*[normalize-space()="${fieldLabel}"]`)
    ).toBeHidden();
  }

  async verifyPageContentLinkTextByKeyValue(
    fieldLabel: string,
    fieldValue: string
  ) {
    let text = await this.page
      .locator(`//*[normalize-space()="${fieldLabel}"]/../..//td//a`)
      .textContent();
    expect(text).toEqual(fieldValue);
  }

  async verifyPresenceOfText(fieldValue: string) {
    let text = await this.page
      .locator(`//div/markdown/p[contains(text(),"${fieldValue}")]`)
      .textContent();
    expect(text).toContain(fieldValue); // TODO An exact match is not done as there is Text from Upper nodes of the Dom Tree Appearing.
  }

  async verifyPresenceOfTitle(fieldValue: string) {
    let text = await this.page
      .locator(`//div/markdown/h2[contains(text(),"${fieldValue}")]`)
      .textContent();
    expect(text).toContain(fieldValue); // TODO An exact match is not done as there is Text from Upper nodes of the Dom Tree Appearing.
  }

  async verifyAttributeValue(expTitleText: string) {
    let imgEle = await this.page.locator('//div/markdown/h2/img');
    let actTitleText = await imgEle.getAttribute('title');

    expect(actTitleText).toEqual(expTitleText);
  }

  async verifyTitleNotPresent(fieldLabel: string) {
    await expect(
      this.page.locator(`//div/markdown/h2[contains(text(),"${fieldLabel}")]`)
    ).not.toBeVisible();
  }

  async verifyTotElemensOnPage(fieldLabel: string, fieldValue: string) {
    await webAction.verifyTotalElements(
      `//*[normalize-space()="${fieldLabel}"]/../..//td[normalize-space()="${fieldValue}"]`,
      2
    );
  }

  async verifydueDates(reqField: string) {
    const dueDate = new Date();
    dueDate.setDate(new Date().getDate());
    let formattedDueDate =
      dateUtilsComponent.formatDateToSpecifiedDateShortFormat(dueDate);

    //Java has replaced the short of September for 'en-GB' locale to be 'Sept' which is failing our tests, this regex is a workaround for that
    if (currentMonth === 8) {
      formattedDueDate = formattedDueDate.replace(/\bSept\b/, 'Sep');
    }

    logger.debug(`New formatted date is ####### ${formattedDueDate}`);
    await this.verifyConfidentialityPageContentByKeyValue(reqField, formattedDueDate);
  }


  async waitForSummaryState(expectedState: string) {
    const homePage = new HomePage(this.page);
    for (let attempt = 0; attempt < 8; attempt++) {
      await homePage.navigateToTab('Summary');
      const summaryState = await this.page
        .locator('#summaryState')
        .textContent()
        .catch(() => '');

      if (summaryState?.includes(expectedState)) {
        return;
      }

      await homePage.delay(5000);
      await homePage.reloadPage();
    }

    await homePage.navigateToTab('Summary');
    await this.verifyPageSectionByKeyValue(
      'Appeal status',
      expectedState
    );
  }


  /*async verifyPresenceOfText(fieldValue: string): Promise<void>{
        await webActions.verifyTextVisibility(fieldValue);
    }*/
}
