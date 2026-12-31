package com.unbora.core

/** Capitais do Brasil e grandes cidades: sugeridas na hora, antes da resposta da rede. */
object KnownCities {
    val all: List<City> = listOf(
        City("São Paulo", "São Paulo", "Brasil", -23.55, -46.63),
        City("Rio de Janeiro", "Rio de Janeiro", "Brasil", -22.91, -43.2),
        City("Brasília", "Distrito Federal", "Brasil", -15.79, -47.88),
        City("Salvador", "Bahia", "Brasil", -12.97, -38.5),
        City("Fortaleza", "Ceará", "Brasil", -3.73, -38.52),
        City("Belo Horizonte", "Minas Gerais", "Brasil", -19.92, -43.94),
        City("Manaus", "Amazonas", "Brasil", -3.12, -60.02),
        City("Curitiba", "Paraná", "Brasil", -25.43, -49.27),
        City("Recife", "Pernambuco", "Brasil", -8.05, -34.9),
        City("Goiânia", "Goiás", "Brasil", -16.68, -49.25),
        City("Belém", "Pará", "Brasil", -1.46, -48.49),
        City("Porto Alegre", "Rio Grande do Sul", "Brasil", -30.03, -51.22),
        City("São Luís", "Maranhão", "Brasil", -2.53, -44.3),
        City("Maceió", "Alagoas", "Brasil", -9.65, -35.72),
        City("Campo Grande", "Mato Grosso do Sul", "Brasil", -20.46, -54.62),
        City("Natal", "Rio Grande do Norte", "Brasil", -5.79, -35.21),
        City("Teresina", "Piauí", "Brasil", -5.09, -42.8),
        City("João Pessoa", "Paraíba", "Brasil", -7.12, -34.86),
        City("Aracaju", "Sergipe", "Brasil", -10.91, -37.07),
        City("Cuiabá", "Mato Grosso", "Brasil", -15.6, -56.1),
        City("Porto Velho", "Rondônia", "Brasil", -8.76, -63.9),
        City("Florianópolis", "Santa Catarina", "Brasil", -27.6, -48.55),
        City("Macapá", "Amapá", "Brasil", 0.03, -51.07),
        City("Rio Branco", "Acre", "Brasil", -9.97, -67.81),
        City("Vitória", "Espírito Santo", "Brasil", -20.32, -40.34),
        City("Boa Vista", "Roraima", "Brasil", 2.82, -60.67),
        City("Palmas", "Tocantins", "Brasil", -10.18, -48.33),
        City("Tóquio", "", "Japão", 35.68, 139.69),
        City("Lisboa", "", "Portugal", 38.72, -9.14),
        City("Porto", "", "Portugal", 41.15, -8.61),
        City("Cairo", "", "Egito", 30.04, 31.24),
        City("Moscou", "", "Rússia", 55.76, 37.62),
        City("Cidade do México", "", "México", 19.43, -99.13),
        City("Seul", "", "Coreia do Sul", 37.57, 126.98),
        City("Mumbai", "", "Índia", 19.08, 72.88),
        City("Atenas", "", "Grécia", 37.98, 23.73),
        City("Nova Iorque", "", "Estados Unidos", 40.71, -74.01),
        City("Bangkok", "", "Tailândia", 13.76, 100.5),
        City("Istambul", "", "Turquia", 41.01, 28.98),
        City("Tel Aviv", "", "Israel", 32.09, 34.78),
        City("Pequim", "", "China", 39.9, 116.41),
        City("Paris", "", "França", 48.86, 2.35),
        City("Hanói", "", "Vietnã", 21.03, 105.85),
        City("Nairóbi", "", "Quênia", -1.29, 36.82),
        City("Berlim", "", "Alemanha", 52.52, 13.4),
        City("Buenos Aires", "", "Argentina", -34.6, -58.38),
        City("Kiev", "", "Ucrânia", 50.45, 30.52),
        City("Londres", "", "Reino Unido", 51.51, -0.13),
        City("Madri", "", "Espanha", 40.42, -3.7),
        City("Barcelona", "", "Espanha", 41.39, 2.17),
        City("Roma", "", "Itália", 41.9, 12.5),
        City("Montevidéu", "", "Uruguai", -34.9, -56.19),
        City("Santiago", "", "Chile", -33.45, -70.67),
    )

    /** [nameOf] dá o nome da cidade no idioma da tela, para achar também por ele. */
    fun matching(query: String, nameOf: (City) -> String = City::name): List<City> {
        val term = fold(query)
        if (term.length < 2) return emptyList()
        return all.filter { city -> listOf(city.name, nameOf(city)).map(::fold).any { it.startsWith(term) || " $term" in it } }
    }

    /** Junta as listas sem repetir a cidade: mesmo nome, em português ou no idioma da tela, a menos de 40 km. */
    fun merge(first: List<City>, second: List<City>, nameOf: (City) -> String = City::name): List<City> =
        first + second.filter { city -> first.none { fold(city.name) in listOf(fold(it.name), fold(nameOf(it))) && it.point.kmTo(city.point) < 40 } }
}
