package cz.geokuk.plugins.casovyfiltr;

import cz.geokuk.framework.Event0;

/** Změnilo se nastavení časového filtru nebo rozsah časů v načtených datech; doručuje se ve vlákně Swingu. */
public class CasovyFiltrZmenenEvent extends Event0<CasovyFiltrModel> {}
