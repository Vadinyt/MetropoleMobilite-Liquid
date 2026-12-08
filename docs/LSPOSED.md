# Module LSPosed — développement v0.2.0

Base exacte : fr.cityway.maas.leticket, prod-6.5.28-3149.0, versionCode 29212333. Les identifiants de layout et de vues ont été relevés dans les APK transmis. Les autres versions désactivent les hooks.

Le module indépendant ne modifie pas l'APK d'origine. Le shader AGSL est repris de [GlassLayer](https://github.com/Mahmud0808/GlassLayer/blob/bd2e7ceeace2ecf05703bf847901eecbf8b96ff5/app/src/main/java/com/drdisagree/glasslayer/xposed/glass/LiquidGlassShader.kt) (GPL-3.0), avec adaptation Java et capture limitée au SurfaceView de la carte d'accueil via PixelCopy. Aucun hook de capture système, authentification, intégrité, paiement ou titre de transport. Les cartes de lignes/arrêts, la navigation et certains en-têtes sont restylés. Fallback opaque si la carte n'est pas disponible ou si le panneau ne la recouvre pas. Le mode AMOLED complet et les animations ne sont pas livrés.

Le module et ses adaptations sont distribués sous GPL-3.0. GlassLayer et ses auteurs conservent leurs droits ; voir upstream pour les attributions. Aucun binaire propriétaire n'est inclus.

Compilation : JDK 17, Android SDK 35, Gradle 8.9, `gradle :module:assembleDebug`. La CI valide la compilation et fournit un artifact si elle réussit. Aucune compatibilité runtime n'est garantie sans test sur appareil. Après installation du module sur un appareil de test, sélectionner uniquement La Métropole Mobilité dans LSPosed puis relancer l'application. Désactiver le module pour revenir à l'interface d'origine. Ne jamais activer sur SystemUI ni FranceConnect.

Diagnostics : filtrer logcat sur MetropoleLiquid ; MAP_BACKDROP_READY indique uniquement une capture réussie, pas un rendu optique validé. Vérifier contraste, navigation, horaires, carte, et absence de régression. Le patch APK v0.1 reste historique.
## v0.9.0-alpha

Menu Compose : getters graphiques InstantColors/Colors limités aux piles d'appel du menu, en excluant les en-têtes et cartes utilisateur. Aucun état de compte modifié. La zone claire du logo est conservée. Les surfaces de recherche et favoris de l'accueil échantillonnent le buffer de carte déjà existant, sans nouvelle capture. La navigation applique une courte animation de sélection uniquement lorsque les animations Android sont activées. Diagnostics : `MENU_COMPOSE_PALETTE_ACTIVE`, `SEARCH_GLASS_RENDERED`, `FAVORITE_GLASS_RENDERED`, `NAV_GLASS_RENDERED`. Les alertes WebView restent officielles. Aucun test visuel v0.9 réalisé.

## v0.10.0-alpha

La boîte de dialogue de localisation est identifiée par son layout animé et ses deux ressources de texte exactes. Seuls son fond, ses contours et les couleurs du texte et des boutons sont modifiés ; aucune autorisation n'est accordée ou refusée par le module. La connexion utilise les vues originales et l'API Android WebView `setAlgorithmicDarkeningAllowed(true)` sur les layouts dédiés. Selon le thème hôte et les styles du site officiel, la page peut rester claire. Aucune injection JavaScript, lecture des champs, modification des liens, clients WebView ou flux FranceConnect. Diagnostics : `LOCATION_DIALOG_STYLED`, `AUTH_NATIVE_THEME`, `AUTH_WEB_DARK_ALLOWED`. Test sur appareil requis.
