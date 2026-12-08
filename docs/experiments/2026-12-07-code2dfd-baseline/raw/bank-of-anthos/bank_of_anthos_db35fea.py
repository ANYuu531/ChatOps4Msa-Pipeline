from codeable_models import CClass, CBundle, add_links, CStereotype, CMetaclass, CEnum, CAttribute 
from metamodels.microservice_dfds_metamodel import * 
from plant_uml_renderer import PlantUMLGenerator 
plantuml_path = "../../plantuml.jar" 
output_directory = "." 
model_name = "bank-of-anthos_db35fea"
balancereader = CClass(service, "balancereader", stereotype_instances = [internal])
ledgerwriter = CClass(service, "ledgerwriter", stereotype_instances = [internal])
transactionhistory = CClass(service, "transactionhistory", stereotype_instances = [internal])
ledgermonolith = CClass(service, "ledgermonolith", stereotype_instances = [internal])
model = CBundle(model_name, elements = ledgermonolith.class_object.get_connected_elements())
def run():
    generator = PlantUMLGenerator()
    generator.plant_uml_jar_path = plantuml_path
    generator.directory = output_directory
    generator.object_model_renderer.left_to_right = True
    generator.generate_object_models(model_name, [model, {}])
    print(f"Generated models in {generator.directory!s}/" + model_name)
if __name__ == "__main__":
    run()