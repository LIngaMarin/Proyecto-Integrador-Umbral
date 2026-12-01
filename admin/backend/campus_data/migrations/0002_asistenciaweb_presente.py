from django.db import migrations, models


class Migration(migrations.Migration):
    dependencies = [('campus_data', '0001_initial')]

    operations = [
        migrations.AddField(
            model_name='asistenciaweb',
            name='presente',
            field=models.BooleanField(db_default=True),
        ),
    ]
