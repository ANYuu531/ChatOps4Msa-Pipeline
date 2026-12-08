from codeable_models import CClass, CBundle, add_links, CStereotype, CMetaclass, CEnum, CAttribute 
from metamodels.microservice_dfds_metamodel import * 
from plant_uml_renderer import PlantUMLGenerator 
plantuml_path = "../../plantuml.jar" 
output_directory = "." 
model_name = "microservice-kubernetes_db3af1b"
catalog = CClass(service, "catalog", stereotype_instances = [web_server, infrastructural], tagged_values = {'Endpoints': '[\'/"catalog\']', 'Web Server': 'Apache httpd', 'Port': 8080})
order = CClass(service, "order", stereotype_instances = [local_logging, internal], tagged_values = {'Endpoints': '[\'/"order\']', 'Port': 8080})
customer = CClass(service, "customer", stereotype_instances = [internal], tagged_values = {'Endpoints': "['/form.html', '/{id}.html', '/list.html']", 'Port': 8080})
user = CClass(external_component, "user", stereotype_instances = [exitpoint, user_stereotype, entrypoint])
add_links({order: catalog}, stereotype_instances = [restful_http])
add_links({order: customer}, stereotype_instances = [restful_http])
add_links({order: order}, stereotype_instances = [restful_http])
add_links({catalog: customer}, stereotype_instances = [restful_http])
add_links({catalog: catalog}, stereotype_instances = [restful_http])
add_links({catalog: order}, stereotype_instances = [restful_http])
add_links({user: catalog}, stereotype_instances = [restful_http])
add_links({catalog: user}, stereotype_instances = [restful_http])
model = CBundle(model_name, elements = customer.class_object.get_connected_elements())
def run():
    generator = PlantUMLGenerator()
    generator.plant_uml_jar_path = plantuml_path
    generator.directory = output_directory
    generator.object_model_renderer.left_to_right = True
    generator.generate_object_models(model_name, [model, {}])
    print(f"Generated models in {generator.directory!s}/" + model_name)
if __name__ == "__main__":
    run()