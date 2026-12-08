package com.backend.cityfix.demo;

import java.util.Arrays;
import java.util.List;

final class DemoScenario {
    private DemoScenario() {}

    enum Perspective {
        CIUDADANO(1), OPERADOR(2), ADMIN(3);

        final int actorId;

        Perspective(int actorId) {
            this.actorId = actorId;
        }
    }

    enum Category {
        ALUMBRADO("Alumbrado Público"), PAVIMENTO("Baches y Pavimento"), LIMPIEZA("Limpieza Urbana"),
        VERDES("Espacios Verdes"), SENALIZACION("Señalización"), OTROS("Otros");

        final String label;

        Category(String label) {
            this.label = label;
        }
    }

    enum Status {
        PENDIENTE("Pendiente"), EN_PROCESO("En Proceso"), RESUELTO("Resuelto"), RECHAZADO("Rechazado");

        final String label;

        Status(String label) {
            this.label = label;
        }
    }

    enum Template {
        LUMINARIA(Category.ALUMBRADO, "Luminaria apagada",
                "Una luminaria de la zona de práctica permanece apagada al anochecer."),
        BACHE(Category.PAVIMENTO, "Bache en la calzada",
                "El pavimento presenta un pozo en el carril de circulación."),
        RESIDUOS(Category.LIMPIEZA, "Residuos sin retirar",
                "Quedaron bolsas junto al punto de recolección del escenario."),
        VEREDA(Category.PAVIMENTO, "Baldosas levantadas",
                "Varias baldosas se levantaron y dificultan el paso peatonal."),
        PLAZA(Category.VERDES, "Banco de plaza deteriorado",
                "Un banco del parque ficticio necesita mantenimiento."),
        CARTEL(Category.SENALIZACION, "Cartel de tránsito torcido",
                "Una señal se inclinó y cuesta leerla desde la calzada."),
        SUMIDERO(Category.OTROS, "Sumidero obstruido",
                "Una rejilla de desagüe del escenario quedó cubierta de hojas.");

        final Category category;
        final String title;
        final String description;

        Template(Category category, String title, String description) {
            this.category = category;
            this.title = title;
            this.description = description;
        }
    }

    enum Location {
        NORTE("Sector ficticio Norte"), SUR("Sector ficticio Sur"), OESTE("Sector ficticio Oeste");

        final String label;

        Location(String label) {
            this.label = label;
        }
    }

    enum CommentPreset {
        CONFIRMO("También observé este problema."),
        GRACIAS("Gracias por avisar."),
        PERSISTE("El problema todavía está presente.");

        final String label;

        CommentPreset(String label) {
            this.label = label;
        }
    }

    enum Observation {
        REVISION("Se programó una revisión del caso."),
        INTERVENCION("Se inició la intervención en la zona de práctica."),
        VERIFICACION("Se verificó el resultado en el escenario de práctica."),
        DERIVACION("El caso requiere la intervención de otra área.");

        final String label;

        Observation(String label) {
            this.label = label;
        }
    }

    record Actor(int id, String name, Perspective perspective) {}
    record Seed(Template template, Location location, Status status, int authorId) {}
    record Choice(String id, String label) {}
    record ClaimTemplate(Template id, Category category, String title, String description) {}
    record CommunityClaim(String title, String description, String category, String location, String status) {}
    record Options(List<ClaimTemplate> templates, List<Choice> locations, List<Choice> statuses,
                   List<Choice> comments, List<Choice> observations) {}

    static final List<Actor> ACTORS = List.of(
            new Actor(1, "Ari Demo", Perspective.CIUDADANO),
            new Actor(2, "Noa Demo", Perspective.OPERADOR),
            new Actor(3, "Sira Demo", Perspective.ADMIN),
            new Actor(4, "Luz Demo", Perspective.CIUDADANO));

    static final List<Seed> SEEDS = List.of(
            new Seed(Template.LUMINARIA, Location.NORTE, Status.EN_PROCESO, 1),
            new Seed(Template.BACHE, Location.SUR, Status.PENDIENTE, 4),
            new Seed(Template.RESIDUOS, Location.OESTE, Status.RESUELTO, 1),
            new Seed(Template.VEREDA, Location.NORTE, Status.PENDIENTE, 4),
            new Seed(Template.PLAZA, Location.SUR, Status.PENDIENTE, 4),
            new Seed(Template.CARTEL, Location.OESTE, Status.PENDIENTE, 1));

    static final List<CommunityClaim> COMMUNITY = SEEDS.stream().map(seed -> new CommunityClaim(
            seed.template.title, seed.template.description, seed.template.category.label, seed.location.label,
            seed.status.label)).toList();

    static final Options OPTIONS = new Options(
            Arrays.stream(Template.values())
                    .map(template -> new ClaimTemplate(template, template.category, template.title, template.description)).toList(),
            Arrays.stream(Location.values()).map(item -> new Choice(item.name(), item.label)).toList(),
            Arrays.stream(Status.values()).map(item -> new Choice(item.name(), item.label)).toList(),
            Arrays.stream(CommentPreset.values()).map(item -> new Choice(item.name(), item.label)).toList(),
            Arrays.stream(Observation.values()).map(item -> new Choice(item.name(), item.label)).toList());

    static String actorName(int id) {
        return ACTORS.get(id - 1).name();
    }
}
