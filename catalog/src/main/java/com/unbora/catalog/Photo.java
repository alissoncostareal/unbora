package com.unbora.catalog;

/** Foto de um lugar. Credito e pagina so existem quando ela vem da Wikimedia; sem eles, veio do site do lugar. */
record Photo(String url, String credit, String page) {}
