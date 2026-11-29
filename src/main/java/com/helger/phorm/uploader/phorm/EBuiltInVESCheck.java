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
package com.helger.phorm.uploader.phorm;

/**
 * The result of checking whether a VESID is a rule set that is built into phorm.
 *
 * @author Philip Helger
 */
public enum EBuiltInVESCheck
{
  /** The VESID is built into phorm */
  FOUND,
  /** phorm is reachable but does not offer this VESID as a built-in rule set */
  NOT_FOUND,
  /** The list of VESIDs of phorm is not available (not configured or not reachable) */
  UNAVAILABLE
}
