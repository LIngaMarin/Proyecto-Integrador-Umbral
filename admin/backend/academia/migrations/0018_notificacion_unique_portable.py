from django.db import migrations, models


class Migration(migrations.Migration):
    dependencies = [('academia', '0017_notificacion')]

    operations = [
        migrations.RemoveConstraint(
            model_name='notificacion',
            name='notificacion_unica_por_asistencia',
        ),
        # MariaDB y PostgreSQL permiten múltiples NULL en un índice único.
        migrations.AddConstraint(
            model_name='notificacion',
            constraint=models.UniqueConstraint(
                fields=['apoderado', 'asistencia'],
                name='notificacion_unica_por_asistencia',
            ),
        ),
    ]
