/*
 * Copyright (C) 2026 Philip Helger (www.helger.com)
 * philip[at]helger[dot]com
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *         http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package com.helger.phorm.uploader.ui.secure;

import java.io.IOException;
import java.util.Locale;

import org.jspecify.annotations.NonNull;

import com.helger.annotation.Nonempty;
import com.helger.base.string.StringHelper;
import com.helger.collection.commons.CommonsArrayList;
import com.helger.collection.commons.ICommonsList;
import com.helger.html.hc.html.forms.HCHiddenField;
import com.helger.html.hc.html.grouping.HCDiv;
import com.helger.html.hc.html.grouping.HCUL;
import com.helger.html.hc.html.tabular.HCCol;
import com.helger.html.hc.html.tabular.HCRow;
import com.helger.html.hc.html.textlevel.HCCode;
import com.helger.html.hc.impl.HCNodeList;
import com.helger.phorm.uploader.config.AppSettings;
import com.helger.phorm.uploader.repo.RepositoryEntry;
import com.helger.phorm.uploader.repo.RepositoryRegistry;
import com.helger.phorm.uploader.repo.ValidateService;
import com.helger.phorm.uploader.repo.ValidationResult;
import com.helger.phorm.uploader.text.ECommonText;
import com.helger.phorm.uploader.text.EValidateText;
import com.helger.phorm.uploader.ui.AbstractAppWebPage;
import com.helger.photon.bootstrap5.button.BootstrapSubmitButton;
import com.helger.photon.bootstrap5.form.BootstrapForm;
import com.helger.photon.bootstrap5.form.BootstrapFormGroup;
import com.helger.photon.bootstrap5.table.BootstrapTable;
import com.helger.photon.bootstrap5.uictrls.ext.BootstrapFileUpload;
import com.helger.photon.core.form.RequestField;
import com.helger.photon.uicore.css.CPageParam;
import com.helger.photon.uicore.html.select.HCExtSelect;
import com.helger.photon.uicore.page.WebPageExecutionContext;
import com.helger.web.fileupload.IFileItem;

/**
 * Check files without writing anything (like <code>scuba validate</code>): the content check is
 * selected by the file extension of each file.
 *
 * @author Philip Helger
 */
public final class PageSecureValidate extends AbstractAppWebPage
{
  private static final String PARAM_REPO = "repo";
  private static final String PARAM_FILE = "file";
  /** The value of the repository select for "no repository" */
  private static final String REPO_NONE = "";

  public PageSecureValidate (@NonNull @Nonempty final String sID)
  {
    super (sID, EValidateText.PAGE_NAME);
  }

  @Override
  protected void fillContent (@NonNull final WebPageExecutionContext aWPEC)
  {
    final HCNodeList aNodeList = aWPEC.getNodeList ();
    final Locale aDisplayLocale = aWPEC.getDisplayLocale ();
    final ValidateService aService = ValidateService.createDefault ();
    final ICommonsList <RepositoryEntry> aOpen = RepositoryRegistry.getInstance ()
                                                                   .getLoadResult ()
                                                                   .getAllEntries ()
                                                                   .getAll (RepositoryEntry::isOpen);
    final String sRepoID = aWPEC.params ().getAsStringTrimmed (PARAM_REPO);

    // Only by POST, as the files are uploaded
    if (aWPEC.hasAction (CPageParam.ACTION_PERFORM) && isPostWithValidNonce (aWPEC))
    {
      final IFileItem [] aFiles = aWPEC.params ().getAllUploadedFileItemsComplete ().get (PARAM_FILE);
      final ICommonsList <IFileItem> aSelected = new CommonsArrayList <> ();
      if (aFiles != null)
        for (final IFileItem aFile : aFiles)
          if (aFile != null && StringHelper.isNotEmpty (aFile.getNameSecure ()))
            aSelected.add (aFile);

      if (aSelected.isEmpty ())
        aNodeList.addChild (error (EValidateText.ERR_NO_FILE.getDisplayTextWithArgs (aDisplayLocale,
                                                                                     Integer.toString (AppSettings.MAX_VALIDATE_FILES),
                                                                                     Long.toString (aService.getMaxSize ()))));
      else
        if (aSelected.size () > AppSettings.MAX_VALIDATE_FILES)
          aNodeList.addChild (error (EValidateText.ERR_TOO_MANY_FILES.getDisplayTextWithArgs (aDisplayLocale,
                                                                                              Integer.toString (AppSettings.MAX_VALIDATE_FILES))));
        else
        {
          final BootstrapTable aTable = new BootstrapTable (HCCol.star (),
                                                            HCCol.star (),
                                                            HCCol.star (),
                                                            HCCol.star (),
                                                            HCCol.star ());
          aTable.addHeaderRow ()
                .addCells (EValidateText.TH_FILE.getDisplayText (aDisplayLocale),
                           EValidateText.TH_EXTENSION.getDisplayText (aDisplayLocale),
                           EValidateText.TH_VALID.getDisplayText (aDisplayLocale),
                           EValidateText.TH_SHA256.getDisplayText (aDisplayLocale),
                           EValidateText.TH_RESULT.getDisplayText (aDisplayLocale));
          int nInvalid = 0;
          for (final IFileItem aFile : aSelected)
          {
            final ValidationResult aResult = aService.validate (sRepoID,
                                                                aFile.getNameSecure (),
                                                                aFile.getSize (),
                                                                () -> {
                                                                  final byte [] aBytes = aFile.directGet ();
                                                                  if (aBytes == null)
                                                                    throw new IOException ("No content");
                                                                  return aBytes;
                                                                });
            if (!aResult.isValid ())
              nInvalid++;
            final HCRow aRow = aTable.addBodyRow ();
            aRow.addCell (aResult.getFileName ());
            aRow.addCell (aResult.getFileExt () == null ? "" : aResult.getFileExt ());
            aRow.addCell ((aResult.isValid () ? ECommonText.YES : ECommonText.NO).getDisplayText (aDisplayLocale));
            aRow.addCell (aResult.getSha256 () == null ? new HCDiv () : new HCCode ().addChild (aResult.getSha256 ()));
            final HCDiv aMessages = new HCDiv ().addChild (aResult.getMessage (aDisplayLocale));
            final ICommonsList <String> aDetails = aResult.getAllDetails ();
            if (aDetails.isNotEmpty ())
            {
              final HCUL aUL = new HCUL ();
              for (final String sDetail : aDetails)
                aUL.addItem (sDetail);
              aMessages.addChild (aUL);
            }
            aRow.addCell (aMessages);
          }
          if (nInvalid == 0)
            aNodeList.addChild (success (EValidateText.ALL_VALID.getDisplayTextWithArgs (aDisplayLocale,
                                                                                         Integer.toString (aSelected.size ()))));
          else
            aNodeList.addChild (error (EValidateText.SOME_INVALID.getDisplayTextWithArgs (aDisplayLocale,
                                                                                          Integer.toString (nInvalid),
                                                                                          Integer.toString (aSelected.size ()))));
          aNodeList.addChild (aTable);
        }
    }

    final BootstrapForm aForm = createFormSelfWithNonce (aWPEC);
    aForm.setEncTypeFileUpload ();
    aForm.addChild (new HCHiddenField (CPageParam.PARAM_ACTION, CPageParam.ACTION_PERFORM));
    aForm.addChild (divWithCode (aDisplayLocale, EValidateText.INTRO, "scuba validate"));
    final HCExtSelect aRepoSelect = new HCExtSelect (new RequestField (PARAM_REPO,
                                                                       StringHelper.isEmpty (sRepoID) ? REPO_NONE
                                                                                                      : sRepoID));
    aRepoSelect.addOption (REPO_NONE, EValidateText.REPO_NONE.getDisplayText (aDisplayLocale));
    for (final RepositoryEntry aOne : aOpen)
      aRepoSelect.addOption (aOne.getID (), aOne.getID () + " (" + aOne.getType () + ")");
    aForm.addFormGroup (new BootstrapFormGroup ().setLabel (EValidateText.LABEL_REPOSITORY.getDisplayText (aDisplayLocale))
                                                 .setCtrl (aRepoSelect)
                                                 .setHelpText (EValidateText.HELP_REPOSITORY.getDisplayText (aDisplayLocale)));
    final BootstrapFileUpload aUpload = new BootstrapFileUpload (PARAM_FILE, aWPEC.getDisplayLocale ());
    aUpload.setCustomPlaceholder (EValidateText.NO_FILES_SELECTED.getDisplayText (aDisplayLocale));
    aUpload.getEditFile ().setMultiple (true);
    aForm.addFormGroup (new BootstrapFormGroup ().setLabelMandatory (EValidateText.LABEL_FILES.getDisplayText (aDisplayLocale))
                                                 .setCtrl (aUpload)
                                                 .setHelpText (EValidateText.HELP_FILES.getDisplayTextWithArgs (aDisplayLocale,
                                                                                                                Integer.toString (AppSettings.MAX_VALIDATE_FILES),
                                                                                                                Long.toString (aService.getMaxSize ()))));
    aForm.addChild (new BootstrapSubmitButton ().addChild (EValidateText.BUTTON_VALIDATE.getDisplayText (aDisplayLocale)));
    aNodeList.addChild (aForm);
  }
}
