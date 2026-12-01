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

import com.helger.html.hc.IHCNode;
import com.helger.html.hc.html.IHCElementWithChildren;
import com.helger.html.hc.html.textlevel.HCSpan;
import com.helger.photon.bootstrap5.dropdown.BootstrapDropdownItem;
import com.helger.photon.bootstrap5.dropdown.BootstrapDropdownMenu;
import com.helger.photon.bootstrap5.nav.BootstrapNavItem;
import com.helger.photon.bootstrap5.navbar.BootstrapNavbarNav;
import com.helger.photon.core.execcontext.ISimpleWebExecutionContext;
import com.helger.photon.core.locale.GlobalLocaleManager;
import com.helger.photon.uictrls.famfam.FamFamFlags;

/**
 * Shared parts of the navigation bars of the public and the secure application.
 *
 * @author Philip Helger
 */
public final class AppNavbarHelper
{
  private AppNavbarHelper ()
  {}

  /**
   * Add a drop down to select the display language. The links are created by ph-oton
   * (<code>getLinkToMenuItem (Locale, String)</code>) so that the locale is transported in the
   * ph-oton request parameters (<code>PhotonRequestParameters</code>). The locales are taken from
   * the ph-oton locale manager.
   *
   * @param aNavbarNav
   *        The navigation to add the drop down to.
   * @param aSWEC
   *        The execution context.
   * @param sMenuItemID
   *        The menu item to stay on when switching the language.
   */
  public static void addLanguageDropdown (@NonNull final BootstrapNavbarNav aNavbarNav,
                                          @NonNull final ISimpleWebExecutionContext aSWEC,
                                          @NonNull final String sMenuItemID)
  {
    final Locale aDisplayLocale = aSWEC.getDisplayLocale ();

    final BootstrapDropdownMenu aMenu = new BootstrapDropdownMenu ().setAlignEnd (true);
    for (final Locale aLocale : GlobalLocaleManager.getInstance ().getAllAvailableLocales ())
    {
      final BootstrapDropdownItem aItem = aMenu.createAndAddItem ();
      aItem.setHref (aSWEC.getLinkToMenuItem (aLocale, sMenuItemID)).setActive (aLocale.equals (aDisplayLocale));
      _addFlagAndName (aItem, aLocale);
    }

    final BootstrapNavItem aNavItem = aNavbarNav.addItem ();
    final HCSpan aLabel = new HCSpan ();
    _addFlagAndName (aLabel, aDisplayLocale);
    aNavItem.addNavDropDown (aLabel, aMenu);
  }

  private static void _addFlagAndName (@NonNull final IHCElementWithChildren <?> aTarget, @NonNull final Locale aLocale)
  {
    // The flag of the country of the locale (Famfam flags of ph-oton)
    final IHCNode aFlag = FamFamFlags.getFlagNodeFromLocale (aLocale);
    if (aFlag != null)
      aTarget.addChild (aFlag).addChild (" ");
    // The language is shown in its own language
    aTarget.addChild (aLocale.getDisplayLanguage (aLocale));
  }
}
