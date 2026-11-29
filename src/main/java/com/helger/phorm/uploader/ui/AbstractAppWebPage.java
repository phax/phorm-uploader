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

import org.jspecify.annotations.NonNull;

import com.helger.annotation.Nonempty;
import com.helger.http.EHttpMethod;
import com.helger.photon.audit.AuditHelper;
import com.helger.photon.bootstrap5.form.BootstrapForm;
import com.helger.photon.bootstrap5.pages.AbstractBootstrapWebPage;
import com.helger.photon.uicore.page.WebPageExecutionContext;

public abstract class AbstractAppWebPage extends AbstractBootstrapWebPage <WebPageExecutionContext>
{
  public AbstractAppWebPage (@NonNull @Nonempty final String sID, @NonNull final String sName)
  {
    super (sID, sName);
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
           .addChild (error ("The security token of the request is missing, invalid or expired. The request was not executed. Please try again."));
      return false;
    }
    return true;
  }
}
