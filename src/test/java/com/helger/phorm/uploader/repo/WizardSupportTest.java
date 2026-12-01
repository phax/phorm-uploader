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
package com.helger.phorm.uploader.repo;

import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.helger.collection.commons.CommonsArrayList;
import com.helger.phorm.uploader.text.EUploadText;
import com.helger.phorm.uploader.text.LocalizedMessage;
import com.helger.text.util.TextHelper;

/**
 * Test class for class {@link WizardSupport}.
 *
 * @author Philip Helger
 */
public final class WizardSupportTest
{
  @Test
  public void testDescribeLocalizedOfAFailedStep ()
  {
    // The text of a failed step contains the details of the upload; this failed once because a
    // StringBuilder was passed as an argument of the strict LocalizedMessage
    final UploadResult aResult = new UploadResult (EUploadOutcome.INVALID,
                                                   LocalizedMessage.of (EUploadText.MSG_NOT_VALID),
                                                   "repo",
                                                   "com.example:a:1",
                                                   ".zip",
                                                   "abc",
                                                   10,
                                                   false,
                                                   new CommonsArrayList <> ("first problem", "second problem"));
    final LocalizedMessage aMessage = WizardSupport._describeLocalized (aResult);
    final String sEnglish = aMessage.getEnglish ();
    assertTrue (sEnglish.contains ("first problem"), sEnglish);
    assertTrue (sEnglish.contains (" - second problem"), sEnglish);
    assertTrue (aMessage.getText (TextHelper.DE).contains ("second problem"));
  }
}
