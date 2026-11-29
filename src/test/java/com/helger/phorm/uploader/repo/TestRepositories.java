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

import java.io.File;
import java.io.IOException;
import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.stream.Stream;

import org.jspecify.annotations.NonNull;

/**
 * Helper to create test repositories on the basis of the example repository in the test resources.
 *
 * @author Philip Helger
 */
public final class TestRepositories
{
  private TestRepositories ()
  {}

  /**
   * @return The directory with the example repository configuration (read-only use only).
   */
  @NonNull
  public static File getExampleDir ()
  {
    try
    {
      return new File (TestRepositories.class.getResource ("/example-repository/repositories.xml").toURI ()).getParentFile ();
    }
    catch (final URISyntaxException ex)
    {
      throw new IllegalStateException (ex);
    }
  }

  /**
   * Copy the content of the example repository to a (new) directory.
   *
   * @param aTarget
   *        The target directory. Is created if necessary.
   * @throws IOException
   *         On IO error
   */
  public static void copyExampleRepository (@NonNull final Path aTarget) throws IOException
  {
    final Path aSource = new File (getExampleDir (), "example-rules").toPath ();
    try (Stream <Path> aStream = Files.walk (aSource))
    {
      for (final Path aPath : aStream.toList ())
      {
        final Path aDest = aTarget.resolve (aSource.relativize (aPath).toString ());
        if (Files.isDirectory (aPath))
          Files.createDirectories (aDest);
        else
          Files.copy (aPath, aDest);
      }
    }
  }

  /**
   * Write a repository configuration with a single local file system repository.
   *
   * @param aConfigFile
   *        The file to write. May not be <code>null</code>.
   * @param sID
   *        The repository ID
   * @param aBaseDir
   *        The base directory of the repository
   * @param bWritable
   *        <code>true</code> to configure the repository as writable
   * @throws IOException
   *         On IO error
   */
  public static void writeConfig (@NonNull final Path aConfigFile,
                                  @NonNull final String sID,
                                  @NonNull final Path aBaseDir,
                                  final boolean bWritable) throws IOException
  {
    Files.writeString (aConfigFile, getConfigXML (sID, aBaseDir, bWritable), StandardCharsets.UTF_8);
  }

  @NonNull
  private static String _getRepositoryElement (@NonNull final String sID,
                                               @NonNull final Path aBaseDir,
                                               final boolean bWritable)
  {
    return "  <repository id=\"" +
           sID +
           "\" type=\"localfs\" toptoc=\"diver-xml\"" +
           (bWritable ? " writable=\"true\"" : "") +
           ">\n    <property name=\"basedir\">" +
           aBaseDir.toAbsolutePath () +
           "</property>\n  </repository>\n";
  }

  @NonNull
  public static String getConfigXML (@NonNull final String sID, @NonNull final Path aBaseDir, final boolean bWritable)
  {
    return "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n" +
           "<repositories xmlns=\"urn:fdc:com:helger:diver:repoconfig:v1.0\">\n" +
           _getRepositoryElement (sID, aBaseDir, bWritable) +
           "</repositories>\n";
  }

  /**
   * Write a configuration with the read-only example repository <code>example-rules</code> and the
   * writable repository <code>upload-rules</code>.
   *
   * @param aConfigFile
   *        The file to write. May not be <code>null</code>.
   * @param aWritableBaseDir
   *        The base directory of the writable repository. May not be <code>null</code>.
   * @throws IOException
   *         On IO error
   */
  public static void writeWebConfig (@NonNull final Path aConfigFile,
                                     @NonNull final Path aWritableBaseDir) throws IOException
  {
    Files.writeString (aConfigFile,
                       "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n" +
                                    "<repositories xmlns=\"urn:fdc:com:helger:diver:repoconfig:v1.0\">\n" +
                                    _getRepositoryElement ("example-rules",
                                                           new File (getExampleDir (), "example-rules").toPath (),
                                                           false) +
                                    _getRepositoryElement ("upload-rules", aWritableBaseDir, true) +
                                    "</repositories>\n",
                       StandardCharsets.UTF_8);
  }
}
