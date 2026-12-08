from codeable_models import CClass, CBundle, add_links, CStereotype, CMetaclass, CEnum, CAttribute 
from metamodels.microservice_dfds_metamodel import * 
from plant_uml_renderer import PlantUMLGenerator 
plantuml_path = "../../plantuml.jar" 
output_directory = "." 
model_name = "ecommerce-microservice-backend-app_695a6d4"
product_service = CClass(service, "product-service", stereotype_instances = [load_balancer, internal, local_logging], tagged_values = {'Port': 8500, 'Endpoints': "['/api/products/{productId}', '/api/categories/{categoryId}', '/api/categories', '/api/products']", 'Load Balancer': 'Spring Cloud', 'Logging Technology': 'Lombok'})
cloud_config = CClass(service, "cloud-config", stereotype_instances = [configuration_server, infrastructural], tagged_values = {'Configuration Server': 'Spring Cloud Config', 'Port': 9296})
api_gateway = CClass(service, "api-gateway", stereotype_instances = [gateway, infrastructural], tagged_values = {'Port': 8080, 'Gateway': 'Spring Cloud Gateway'})
shipping_service = CClass(service, "shipping-service", stereotype_instances = [load_balancer, internal, local_logging], tagged_values = {'Port': 8600, 'Load Balancer': 'Spring Cloud', 'Endpoints': "['/api/shippings/{orderId}/{productId}', '/api/shippings', '/api/shippings/find', '/api/shippings/delete']", 'Logging Technology': 'Lombok'})
payment_service = CClass(service, "payment-service", stereotype_instances = [load_balancer, internal, local_logging], tagged_values = {'Endpoints': "['/api/payments/{paymentId}', '/api/payments']", 'Port': 8400, 'Load Balancer': 'Spring Cloud', 'Logging Technology': 'Lombok'})
favourite_service = CClass(service, "favourite-service", stereotype_instances = [load_balancer, internal, local_logging], tagged_values = {'Load Balancer': 'Spring Cloud', 'Port': 8800, 'Endpoints': "['/api/favourites/find', '/api/favourites', '/api/favourites/{userId}/{productId}/{likeDate}', '/api/favourites/delete']", 'Logging Technology': 'Lombok'})
order_service = CClass(service, "order-service", stereotype_instances = [load_balancer, internal, local_logging], tagged_values = {'Load Balancer': 'Spring Cloud', 'Endpoints': "['/api/orders', '/api/carts', '/api/carts/{cartId}', '/api/orders/{orderId}']", 'Port': 8300, 'Logging Technology': 'Lombok'})
service_discovery = CClass(service, "service-discovery", stereotype_instances = [service_discovery, infrastructural], tagged_values = {'Port': 8761, 'Service Discovery': 'Eureka'})
user_service = CClass(service, "user-service", stereotype_instances = [load_balancer, internal, local_logging], tagged_values = {'Endpoints': "['/api/credentials', '/api/users/{userId}', '/api/credentials/username/{username}', '/api/users/username/{username}', '/api/address/{addressId}', '/api/verificationTokens/{verificationTokenId}', '/api/users', '/api/credentials/{credentialId}', '/api/verificationTokens', '/api/address']", 'Load Balancer': 'Spring Cloud', 'Logging Technology': 'Lombok', 'Port': 8700})
proxy_client = CClass(service, "proxy-client", stereotype_instances = [load_balancer, internal, local_logging], tagged_values = {'Endpoints': "['/api/shippings/{orderId}/{productId}', '/api/categories', '/api/users/{userId}', '/api/payments/{paymentId}', '/api/credentials/username/{username}', '/api/address/{addressId}', '/api/carts/{cartId}', '/api/users', '/api/credentials', '/api/orders', '/api/favourites/{userId}/{productId}/{likeDate}', '/api/carts', '/api/shippings', '/api/credentials/{credentialId}', '/api/verificationTokens', '/api/address', '/api/favourites/delete', '/api/favourites/find', '/api/authenticate', '/api/products', '/api/favourites', '/api/authenticate/jwt/{jwt}', '/api/orders/{orderId}', '/api/payments', '/api/products/{productId}', '/api/users/username/{username}', '/api/verificationTokens/{verificationTokenId}', '/api/shippings/delete', '/api/shippings/find', '/api/categories/{categoryId}']", 'Port': 8900, 'Load Balancer': 'Spring Cloud', 'Logging Technology': 'Lombok'})
zipkin_server = CClass(service, "zipkin-server", stereotype_instances = [tracing_server, infrastructural], tagged_values = {'Tracing Server': 'Zipkin'})
github_repository = CClass(external_component, "github-repository", stereotype_instances = [github_repository, entrypoint], tagged_values = {'URL': 'https://github.com/SelimHorri/cloud-config-server'})
user = CClass(external_component, "user", stereotype_instances = [user_stereotype, exitpoint, entrypoint])
add_links({github_repository: cloud_config}, stereotype_instances = [restful_http])
add_links({cloud_config: product_service}, stereotype_instances = [restful_http])
add_links({cloud_config: api_gateway}, stereotype_instances = [restful_http])
add_links({cloud_config: shipping_service}, stereotype_instances = [restful_http])
add_links({cloud_config: payment_service}, stereotype_instances = [restful_http])
add_links({cloud_config: favourite_service}, stereotype_instances = [restful_http])
add_links({cloud_config: order_service}, stereotype_instances = [restful_http])
add_links({cloud_config: user_service}, stereotype_instances = [restful_http])
add_links({cloud_config: proxy_client}, stereotype_instances = [restful_http])
add_links({favourite_service: service_discovery}, stereotype_instances = [restful_http, load_balanced_link], tagged_values = {'Load Balancer': 'Spring Cloud'})
add_links({order_service: service_discovery}, stereotype_instances = [restful_http, load_balanced_link], tagged_values = {'Load Balancer': 'Spring Cloud'})
add_links({cloud_config: service_discovery}, stereotype_instances = [restful_http])
add_links({product_service: service_discovery}, stereotype_instances = [restful_http, load_balanced_link], tagged_values = {'Load Balancer': 'Spring Cloud'})
add_links({shipping_service: service_discovery}, stereotype_instances = [restful_http, load_balanced_link], tagged_values = {'Load Balancer': 'Spring Cloud'})
add_links({proxy_client: service_discovery}, stereotype_instances = [restful_http, load_balanced_link], tagged_values = {'Load Balancer': 'Spring Cloud'})
add_links({service_discovery: api_gateway}, stereotype_instances = [restful_http])
add_links({user_service: service_discovery}, stereotype_instances = [restful_http, load_balanced_link], tagged_values = {'Load Balancer': 'Spring Cloud'})
add_links({payment_service: service_discovery}, stereotype_instances = [restful_http, load_balanced_link], tagged_values = {'Load Balancer': 'Spring Cloud'})
add_links({user: api_gateway}, stereotype_instances = [restful_http])
add_links({api_gateway: user}, stereotype_instances = [restful_http])
add_links({api_gateway: product_service}, stereotype_instances = [restful_http])
add_links({api_gateway: favourite_service}, stereotype_instances = [restful_http])
add_links({api_gateway: order_service}, stereotype_instances = [restful_http])
add_links({api_gateway: proxy_client}, stereotype_instances = [restful_http])
add_links({api_gateway: payment_service}, stereotype_instances = [restful_http])
add_links({api_gateway: shipping_service}, stereotype_instances = [restful_http])
add_links({api_gateway: user_service}, stereotype_instances = [restful_http])
model = CBundle(model_name, elements = zipkin_server.class_object.get_connected_elements())
def run():
    generator = PlantUMLGenerator()
    generator.plant_uml_jar_path = plantuml_path
    generator.directory = output_directory
    generator.object_model_renderer.left_to_right = True
    generator.generate_object_models(model_name, [model, {}])
    print(f"Generated models in {generator.directory!s}/" + model_name)
if __name__ == "__main__":
    run()