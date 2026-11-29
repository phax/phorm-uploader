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

import org.jspecify.annotations.NonNull;

/**
 * An action on an opened repository that is executed while the repository storage is guaranteed to
 * stay open, see {@link RepositoryRegistry#withReadAccess(String, IRepositoryAction)} and
 * {@link RepositoryRegistry#withWriteAccess(String, long, IRepositoryAction)}.
 *
 * @author Philip Helger
 * @param <T>
 *        The result type
 */
@FunctionalInterface
public interface IRepositoryAction <T>
{
  /**
   * @param aEntry
   *        The repository. The storage of it is open. May not be <code>null</code>. Don't keep it
   *        after this method returned.
   * @return The result of the action
   */
  T execute (@NonNull RepositoryEntry aEntry);
}
