INSERT INTO roles (nombre) VALUES ('ADMIN'), ('OPERADOR'), ('CIUDADANO');

INSERT INTO estados (nombre) VALUES ('Pendiente'), ('En Proceso'), ('Resuelto'), ('Rechazado');

INSERT INTO categorias (nombre, descripcion) VALUES
    ('Alumbrado Público', 'Problemas con el alumbrado de calles y espacios públicos'),
    ('Baches y Pavimento', 'Problemas en calles, veredas y pavimento'),
    ('Limpieza Urbana', 'Problemas de limpieza y recolección de residuos'),
    ('Espacios Verdes', 'Mantenimiento de plazas y espacios verdes'),
    ('Señalización', 'Problemas con señales de tránsito y urbanas'),
    ('Otros', 'Otros problemas urbanos');
