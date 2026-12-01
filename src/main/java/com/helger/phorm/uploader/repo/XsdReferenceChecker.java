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

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

import javax.xml.XMLConstants;

import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

import com.helger.annotation.concurrent.Immutable;
import com.helger.base.io.nonblocking.NonBlockingByteArrayInputStream;
import com.helger.base.string.StringHelper;
import com.helger.collection.commons.CommonsArrayList;
import com.helger.collection.commons.ICommonsList;
import com.helger.diagnostics.error.list.ErrorList;
import com.helger.io.file.FilenameHelper;
import com.helger.phive.xml.zip.InMemoryZipContent;
import com.helger.xml.EXMLParserFeature;
import com.helger.xml.serialize.read.DOMReader;
import com.helger.xml.serialize.read.DOMReaderSettings;
import com.helger.phorm.uploader.text.EWizardMessageText;
import com.helger.phorm.uploader.text.LocalizedMessage;

/**
 * Checks the references of XML Schemas to other XML Schemas (<code>include</code>,
 * <code>import</code> with a <code>schemaLocation</code>, <code>redefine</code> and
 * <code>override</code>). phive resolves them only within the ZIP of the resource (type
 * <code>zip</code>), for a single XSD (type <code>xsd</code>) not at all. A reference that is not
 * resolved there would be looked up elsewhere (file system, network) by the XML Schema processor -
 * the uploader must not do that, and a VES that depends on it is no good rule set. The XML Schemas
 * are only parsed, nothing is loaded from outside.
 *
 * @author Philip Helger
 */
@Immutable
final class XsdReferenceChecker
{
  private static final String [] REFERENCE_ELEMENTS = { "include", "import", "redefine", "override" };

  private XsdReferenceChecker ()
  {}

  /**
   * Parse an XML document (XML Schema, XSLT) safely: no external entities and no external DTD are
   * loaded.
   *
   * @param aIS
   *        The XML to parse. May not be <code>null</code>.
   * @return <code>null</code> if it is not well-formed.
   */
  @Nullable
  static Document parseXML (@NonNull final InputStream aIS)
  {
    final DOMReaderSettings aDRS = new DOMReaderSettings ();
    aDRS.setFeatureValue (EXMLParserFeature.SECURE_PROCESSING, true)
        .setFeatureValue (EXMLParserFeature.DISALLOW_DOCTYPE_DECL, false)
        .setFeatureValue (EXMLParserFeature.EXTERNAL_GENERAL_ENTITIES, false)
        .setFeatureValue (EXMLParserFeature.EXTERNAL_PARAMETER_ENTITIES, false)
        .setFeatureValue (EXMLParserFeature.LOAD_EXTERNAL_DTD, false);
    aDRS.exceptionCallbacks ().removeAll ();
    return DOMReader.readXMLDOM (aIS, aDRS);
  }

  /**
   * @return All the <code>schemaLocation</code> values of the references of an XML Schema. A
   *         namespace-only <code>import</code> has no schema location and is not contained.
   */
  @NonNull
  private static ICommonsList <String> _getSchemaLocations (@Nullable final Document aDoc)
  {
    final ICommonsList <String> ret = new CommonsArrayList <> ();
    if (aDoc != null)
      for (final String sElement : REFERENCE_ELEMENTS)
      {
        final NodeList aNodes = aDoc.getElementsByTagNameNS (XMLConstants.W3C_XML_SCHEMA_NS_URI, sElement);
        for (int i = 0; i < aNodes.getLength (); ++i)
        {
          final String sLocation = ((Element) aNodes.item (i)).getAttribute ("schemaLocation");
          if (StringHelper.isNotEmpty (sLocation))
            ret.add (sLocation.trim ());
        }
      }
    return ret;
  }

  /**
   * Check a single XML Schema (resource type <code>xsd</code>): it must not reference other XML
   * Schemas, because phive does not resolve them for this resource type.
   *
   * @param aContent
   *        The XSD content. May not be <code>null</code>.
   * @param aErrors
   *        The list that receives the errors. May not be <code>null</code>.
   */
  static void checkSingleXsd (@NonNull final byte [] aContent, @NonNull final ICommonsList <LocalizedMessage> aErrors)
  {
    try (final InputStream aIS = new NonBlockingByteArrayInputStream (aContent))
    {
      for (final String sLocation : _getSchemaLocations (parseXML (aIS)))
        aErrors.add (LocalizedMessage.of (EWizardMessageText.XSD_REF_SINGLE, sLocation));
    }
    catch (final IOException ex)
    {
      // Cannot happen for a byte array
      aErrors.add (LocalizedMessage.of (EWizardMessageText.XSD_NOT_READ));
    }
  }

  /**
   * @param aZip
   *        The ZIP content. May not be <code>null</code>.
   * @param sExtension
   *        The file extension to look for, including the dot, in lower case. May not be
   *        <code>null</code>.
   * @return The paths of all entries with that file extension (case insensitive) without a leading
   *         slash, as they are used as main file. The folder <code>__MACOSX/</code> is ignored.
   */
  @NonNull
  static ICommonsList <String> getAllEntriesWithExtension (@NonNull final InMemoryZipContent aZip,
                                                           @NonNull final String sExtension)
  {
    final ICommonsList <String> ret = new CommonsArrayList <> ();
    for (final String sPath : aZip.getAllEntryPaths ())
      if (!ZipHelper.isIgnoredZipEntry (sPath) && sPath.toLowerCase (Locale.ROOT).endsWith (sExtension))
        ret.add (sPath.startsWith ("/") ? sPath.substring (1) : sPath);
    return ret;
  }

  /**
   * @param aZip
   *        The ZIP content. May not be <code>null</code>.
   * @return The paths of all XSD entries (file extension <code>.xsd</code>, case insensitive),
   *         without a leading slash, as they are used as main XML Schema. The folder
   *         <code>__MACOSX/</code> is ignored.
   */
  @NonNull
  static ICommonsList <String> getAllXsdEntries (@NonNull final InMemoryZipContent aZip)
  {
    return getAllEntriesWithExtension (aZip, ".xsd");
  }

  /**
   * Check that all XML Schemas that are reachable from the main XML Schema only reference other XML
   * Schemas inside the ZIP. The path is resolved relative to the referencing XML Schema, like phive
   * does.
   *
   * @param aZip
   *        The ZIP content. May not be <code>null</code>.
   * @param sMain
   *        The unified path of the main XML Schema. It must exist in the ZIP.
   * @param aErrors
   *        The list that receives the errors. May not be <code>null</code>.
   * @param aWarnings
   *        The list that receives the warnings. May not be <code>null</code>.
   */
  static void checkZip (@NonNull final InMemoryZipContent aZip,
                        @NonNull final String sMain,
                        @NonNull final ICommonsList <LocalizedMessage> aErrors,
                        @NonNull final ICommonsList <LocalizedMessage> aWarnings)
  {
    final Set <String> aVisited = new HashSet <> ();
    final Deque <String> aQueue = new ArrayDeque <> ();
    aVisited.add (sMain);
    aQueue.add (sMain);
    while (!aQueue.isEmpty ())
    {
      final String sPath = aQueue.poll ();
      final Document aDoc;
      try (final InputStream aIS = aZip.getEntryInputStream (sPath))
      {
        if (aIS == null)
        {
          aErrors.add (LocalizedMessage.of (EWizardMessageText.XSD_ZIP_NO_ENTRY, sPath));
          continue;
        }
        aDoc = parseXML (aIS);
      }
      catch (final IOException ex)
      {
        aErrors.add (LocalizedMessage.of (EWizardMessageText.XSD_ZIP_ENTRY_NOT_READ, sPath));
        continue;
      }
      if (aDoc == null)
      {
        aErrors.add (LocalizedMessage.of (EWizardMessageText.XSD_ZIP_ENTRY_NOT_XML, sPath));
        continue;
      }

      for (final String sLocation : _getSchemaLocations (aDoc))
      {
        if (sLocation.contains (":") || sLocation.startsWith ("/") || sLocation.startsWith ("\\"))
        {
          aErrors.add (LocalizedMessage.of (EWizardMessageText.XSD_REF_OUTSIDE_ZIP, sPath, sLocation));
          continue;
        }
        String sBasePath = FilenameHelper.getPath (sPath);
        if (!StringHelper.endsWith (sBasePath, '/'))
          sBasePath += '/';
        final String sResolved = InMemoryZipContent.getUnifiedPath (FilenameHelper.getCleanPath (sBasePath +
                                                                                                 sLocation));
        if (!aZip.containsEntry (sResolved))
        {
          aErrors.add (LocalizedMessage.of (EWizardMessageText.XSD_REF_NOT_IN_ZIP, sPath, sLocation));
          continue;
        }
        if (aVisited.add (sResolved))
          aQueue.add (sResolved);
      }
    }

    // Not an error, but most likely a mistake
    for (final String sXsd : getAllXsdEntries (aZip))
      if (!aVisited.contains (InMemoryZipContent.getUnifiedPath (sXsd)))
        aWarnings.add (LocalizedMessage.of (EWizardMessageText.XSD_NOT_REFERENCED, sXsd));
  }

  /**
   * Convert the errors of an {@link ErrorList} to texts.
   *
   * @param aErrorList
   *        The error list. May not be <code>null</code>.
   * @param aTarget
   *        The list to add the texts to. May not be <code>null</code>.
   */
  static void addAll (@NonNull final ErrorList aErrorList, @NonNull final ICommonsList <LocalizedMessage> aTarget)
  {
    aErrorList.forEach (x -> aTarget.add (LocalizedMessage.plain (x.getAsStringLocaleIndepdent ())));
  }
}
