from django.db import migrations, models


class Migration(migrations.Migration):
    dependencies = [('academia', '0018_notificacion_unique_portable')]
    operations = [
        migrations.AddField(
            model_name='perfil', name='tema_campus',
            field=models.CharField(max_length=6, default='claro', choices=[('claro', 'Claro'), ('oscuro', 'Oscuro')]),
        ),
    ]
