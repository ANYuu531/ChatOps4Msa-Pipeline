from codeable_models import CClass, CBundle, add_links, CStereotype, CMetaclass, CEnum, CAttribute 
from metamodels.microservice_dfds_metamodel import * 
from plant_uml_renderer import PlantUMLGenerator 
plantuml_path = "../../plantuml.jar" 
output_directory = "." 
model_name = "robot-shop_55292e2"
shipping = CClass(service, "shipping", stereotype_instances = [internal, local_logging], tagged_values = {'Port': 8080})
rabbitmq = CClass(service, "rabbitmq", stereotype_instances = [message_broker, infrastructural], tagged_values = {'Message Broker': 'RabbitMQ'})
mysql = CClass(service, "mysql", stereotype_instances = [internal])
mongodb = CClass(service, "mongodb", stereotype_instances = [internal])
web_app = CClass(service, "web-app", stereotype_instances = [web_application, infrastructural], tagged_values = {'Web Application': 'Nginx'})
model = CBundle(model_name, elements = web_app.class_object.get_connected_elements())
def run():
    generator = PlantUMLGenerator()
    generator.plant_uml_jar_path = plantuml_path
    generator.directory = output_directory
    generator.object_model_renderer.left_to_right = True
    generator.generate_object_models(model_name, [model, {}])
    print(f"Generated models in {generator.directory!s}/" + model_name)
if __name__ == "__main__":
    run()