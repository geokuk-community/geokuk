package cz.geokuk.plugins.kesoid.sestaveni;

import java.io.File;

/** Zdroj keší (soubor GPX nebo zip, databáze, fotka), ze kterého záznam přišel. Při načítání je jeden na zdroj. */
public record Zdroj(File soubor) {}
