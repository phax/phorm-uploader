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
package com.helger.phorm.uploader.ui;

import java.util.Locale;

import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

import com.helger.annotation.Nonempty;
import com.helger.html.hc.html.grouping.HCDiv;
import com.helger.html.hc.html.textlevel.HCA;
import com.helger.html.hc.html.textlevel.HCCode;
import com.helger.http.EHttpMethod;
import com.helger.phorm.uploader.text.EAppPageText;
import com.helger.phorm.uploader.text.ERepositoryText;
import com.helger.phorm.uploader.ui.secure.CMenuSecure;
import com.helger.photon.audit.AuditHelper;
import com.helger.photon.bootstrap5.alert.BootstrapWarnBox;
import com.helger.photon.bootstrap5.form.BootstrapForm;
import com.helger.photon.bootstrap5.pages.AbstractBootstrapWebPage;
import com.helger.photon.uicore.page.WebPageExecutionContext;
import com.helger.text.display.IHasDisplayTextWithArgs;
import com.helger.text.util.TextHelper;

public abstract class AbstractAppWebPage extends AbstractBootstrapWebPage <WebPageExecutionContext>
{
  /** The marker of the position of the code part in a text, see {@link #divWithCode} */
  private static final String CODE_MARKER = "\uE000";
  /** The end of the marker of a code part, see {@link #divWithCodes} */
  private static final String CODE_MARKER_END = "\uE001";

  public AbstractAppWebPage (@NonNull @Nonempty final String sID, @NonNull final String sName)
  {
    super (sID, sName);
  }

  /**
   * Constructor with a German and English name of the page, which is also used in the menu.
   *
   * @param sID
   *        The page ID. May neither be <code>null</code> nor empty.
   * @param aName
   *        The name of the page as a text enum. May not be <code>null</code>.
   */
  public AbstractAppWebPage (@NonNull @Nonempty final String sID, @NonNull final IHasDisplayTextWithArgs aName)
  {
    super (sID,
           TextHelper.create_DE_EN (aName.getDisplayText (TextHelper.DE), aName.getDisplayText (TextHelper.EN)));
  }

  /**
   * Create a warning that links to another page in the middle of the sentence: text before, the
   * name of the page as a link, text after.
   *
   * @param aWPEC
   *        The execution context. May not be <code>null</code>.
   * @param aBefore
   *        The text before the link. May not be <code>null</code>.
   * @param sMenuItemID
   *        The menu item (page) to link to. May neither be <code>null</code> nor empty.
   * @param aLinkText
   *        The text of the link, usually the name of the page. May not be <code>null</code>.
   * @param aAfter
   *        The text after the link. May not be <code>null</code>.
   * @return The new warning box. Never <code>null</code>.
   */
  @NonNull
  protected final BootstrapWarnBox warnWithPageLink (@NonNull final WebPageExecutionContext aWPEC,
                                                     @NonNull final IHasDisplayTextWithArgs aBefore,
                                                     @NonNull @Nonempty final String sMenuItemID,
                                                     @NonNull final IHasDisplayTextWithArgs aLinkText,
                                                     @NonNull final IHasDisplayTextWithArgs aAfter)
  {
    final Locale aDisplayLocale = aWPEC.getDisplayLocale ();
    return warn ().addChild (aBefore.getDisplayText (aDisplayLocale))
                  .addChild (new HCA (aWPEC.getLinkToMenuItem (sMenuItemID)).addChild (aLinkText.getDisplayText (aDisplayLocale)))
                  .addChild (aAfter.getDisplayText (aDisplayLocale));
  }

  /**
   * Create a warning with a text before and after a link to the page "Repositories".
   *
   * @param aWPEC
   *        The execution context. May not be <code>null</code>.
   * @param aBefore
   *        The text before the link. May not be <code>null</code>.
   * @param aAfter
   *        The text after the link. May not be <code>null</code>.
   * @return The new warning box. Never <code>null</code>.
   */
  @NonNull
  protected final BootstrapWarnBox warnWithRepositoriesLink (@NonNull final WebPageExecutionContext aWPEC,
                                                             @NonNull final IHasDisplayTextWithArgs aBefore,
                                                             @NonNull final IHasDisplayTextWithArgs aAfter)
  {
    return warnWithPageLink (aWPEC, aBefore, CMenuSecure.MENU_REPOSITORIES, ERepositoryText.PAGE_NAME, aAfter);
  }

  /**
   * Create a div with a text of a text enum, in which the first argument <code>{0}</code> is shown
   * as code (for example a command of the CLI).
   *
   * @param aDisplayLocale
   *        The locale to resolve the text in. May not be <code>null</code>.
   * @param aText
   *        The text, that contains <code>{0}</code>. May not be <code>null</code>.
   * @param sCode
   *        The code to show as <code>{0}</code>. May not be <code>null</code>.
   * @param aArgs
   *        The further arguments <code>{1}</code> and so on. May be <code>null</code>.
   * @return The new div. Never <code>null</code>.
   */
  @NonNull
  protected static HCDiv divWithCode (@NonNull final Locale aDisplayLocale,
                                      @NonNull final IHasDisplayTextWithArgs aText,
                                      @NonNull final String sCode,
                                      @Nullable final Object... aArgs)
  {
    final int nArgs = aArgs == null ? 0 : aArgs.length;
    final Object [] aAllArgs = new Object [1 + nArgs];
    aAllArgs[0] = CODE_MARKER;
    for (int i = 0; i < nArgs; ++i)
      aAllArgs[1 + i] = String.valueOf (aArgs[i]);
    final String sResolved = aText.getDisplayTextWithArgs (aDisplayLocale, aAllArgs);
    final HCDiv ret = new HCDiv ();
    final int nIndex = sResolved.indexOf (CODE_MARKER);
    if (nIndex < 0)
      return ret.addChild (sResolved);
    return ret.addChild (sResolved.substring (0, nIndex))
              .addChild (new HCCode ().addChild (sCode))
              .addChild (sResolved.substring (nIndex + CODE_MARKER.length ()));
  }

  /**
   * Create a div with a text of a text enum, in which each of the arguments <code>{0}</code>,
   * <code>{1}</code> and so on is shown as code (for example a command of the CLI or a path).
   *
   * @param aDisplayLocale
   *        The locale to resolve the text in. May not be <code>null</code>.
   * @param aText
   *        The text, that contains <code>{0}</code> and so on. May not be <code>null</code>.
   * @param aCodes
   *        The codes to show as <code>{0}</code>, <code>{1}</code> and so on. May not be
   *        <code>null</code>.
   * @return The new div. Never <code>null</code>.
   */
  @NonNull
  protected static HCDiv divWithCodes (@NonNull final Locale aDisplayLocale,
                                       @NonNull final IHasDisplayTextWithArgs aText,
                                       @NonNull final String... aCodes)
  {
    final Object [] aArgs = new Object [aCodes.length];
    for (int i = 0; i < aCodes.length; ++i)
      aArgs[i] = CODE_MARKER + i + CODE_MARKER_END;
    final String sResolved = aText.getDisplayTextWithArgs (aDisplayLocale, aArgs);
    final HCDiv ret = new HCDiv ();
    int nStart = 0;
    while (true)
    {
      final int nBegin = sResolved.indexOf (CODE_MARKER, nStart);
      if (nBegin < 0)
        break;
      final int nEnd = sResolved.indexOf (CODE_MARKER_END, nBegin);
      final int nIndex = Integer.parseInt (sResolved.substring (nBegin + CODE_MARKER.length (), nEnd));
      ret.addChild (sResolved.substring (nStart, nBegin)).addChild (new HCCode ().addChild (aCodes[nIndex]));
      nStart = nEnd + CODE_MARKER_END.length ();
    }
    return ret.addChild (sResolved.substring (nStart));
  }

  /**
   * Create a form that posts to this page and contains the CSRF nonce of the session. Use this for
   * every form that triggers an action, and check the nonce on the receiving side with
   * {@link #isPostWithValidNonce(WebPageExecutionContext)}.
   *
   * @param aWPEC
   *        The web page execution context. May not be <code>null</code>.
   * @return The new form. Never <code>null</code>.
   */
  @NonNull
  protected final BootstrapForm createFormSelfWithNonce (@NonNull final WebPageExecutionContext aWPEC)
  {
    final BootstrapForm ret = getUIHandler ().createFormSelf (aWPEC);
    // Add the nonce for the CSRF check (null if the prevention is disabled)
    ret.addChild (getCSRFHandler ().createCSRFNonceField ());
    return ret;
  }

  /**
   * Check if the current request is a POST request with the valid CSRF nonce of the session. For a
   * POST request with a missing, wrong or expired nonce, an error message is added to the page, the
   * failure is audited and a new nonce is created; the request must not be executed.
   *
   * @param aWPEC
   *        The web page execution context. May not be <code>null</code>.
   * @return <code>true</code> only for a POST request with a valid nonce.
   */
  protected final boolean isPostWithValidNonce (@NonNull final WebPageExecutionContext aWPEC)
  {
    if (aWPEC.getRequestScope ().getHttpMethod () != EHttpMethod.POST)
      return false;

    if (getCSRFHandler ().checkCSRFNonce (aWPEC).isBreak ())
    {
      AuditHelper.onAuditExecuteFailure ("csrf-check", getID ());
      aWPEC.getNodeList ()
           .addChild (error (EAppPageText.ERR_CSRF.getDisplayText (aWPEC.getDisplayLocale ())));
      return false;
    }
    return true;
  }
}
