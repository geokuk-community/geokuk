/**
 * Sestavení kešoidů z nativních záznamů: rozhraní, přes které procáky pluginů vytvářejí kešoidy a waypointy, hlásí vazby zdrojů a ohlašují souvislosti mezi kešoidy
 * ({@link cz.geokuk.plugins.kesoid.sestaveni.KesoidBuilder#souvisi}), a údaje bodu společné všem formátům zdrojů.
 * Implementace ({@code SestavovacKesoidu}) je v {@code importek}, pluginy znají jen tato rozhraní.
 */
package cz.geokuk.plugins.kesoid.sestaveni;
