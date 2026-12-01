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

import java.util.Comparator;

import org.jspecify.annotations.NonNull;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.helger.annotation.concurrent.Immutable;
import com.helger.annotation.style.ReturnsMutableCopy;
import com.helger.base.string.StringHelper;
import com.helger.collection.commons.CommonsArrayList;
import com.helger.collection.commons.ICommonsList;
import com.helger.io.resource.ClassPathResource;
import com.helger.scuba.phive.codelists.SPDXHelper;
import com.helger.xml.microdom.IMicroDocument;
import com.helger.xml.microdom.IMicroElement;
import com.helger.xml.microdom.serialize.MicroReader;

/**
 * Provides all SPDX license IDs with their names, to fill a selection list. The
 * {@link SPDXHelper} of ph-scuba validates a single ID but cannot list them, so the list that it
 * contains is read here as well. If that resource cannot be read, the list is empty and the
 * selection offers no license (the problem is logged).
 *
 * @author Philip Helger
 */
@Immutable
public final class SpdxLicenses
{
  /** The resource of ph-scuba-phive that {@link SPDXHelper} reads as well */
  private static final String RESOURCE_PATH = "external/codelists/spdx.xml";

  private static final Logger LOGGER = LoggerFactory.getLogger (SpdxLicenses.class);

  /** A single license. */
  public record Entry (@NonNull String id, @NonNull String name)
  {}

  private static final ICommonsList <Entry> ALL = new CommonsArrayList <> ();

  static
  {
    try
    {
      final IMicroDocument aDoc = MicroReader.readMicroXML (new ClassPathResource (RESOURCE_PATH,
                                                                                   SPDXHelper.class.getClassLoader ()));
      if (aDoc == null || aDoc.getDocumentElement () == null)
        LOGGER.warn ("Failed to read the SPDX license list '" + RESOURCE_PATH + "'");
      else
      {
        for (final IMicroElement eLicense : aDoc.getDocumentElement ().getAllChildElements ())
        {
          final String sID = eLicense.getAttributeValue ("id");
          if (StringHelper.isNotEmpty (sID))
          {
            final String sName = eLicense.getAttributeValue ("name");
            ALL.add (new Entry (sID, StringHelper.isEmpty (sName) ? sID : sName));
          }
        }
        ALL.sort (Comparator.comparing (Entry::id, String.CASE_INSENSITIVE_ORDER));
      }
    }
    catch (final RuntimeException ex)
    {
      LOGGER.warn ("Failed to read the SPDX license list '" + RESOURCE_PATH + "'", ex);
    }
  }

  private SpdxLicenses ()
  {}

  /**
   * @return All known licenses, sorted by ID (case insensitive). Never <code>null</code> but maybe
   *         empty.
   */
  @NonNull
  @ReturnsMutableCopy
  public static ICommonsList <Entry> getAll ()
  {
    return ALL.getClone ();
  }
}
