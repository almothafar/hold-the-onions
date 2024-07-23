# YUM Controller

A project to control your dietary habits!

## Introduction

This is an assignment project from Atypon/Wiley, using https://spoonacular.com/food-api/docs API, create a web spring boot application that uses the API from the client side and
appealingly displays recipes.

There should be two main features of this application:

### UI

* **Search Recipes**
* **Display information about the recipe**

### API Only

* **Get recipe details with ability to exclude ingredient and calculate calories**
    * Please note that this will still get all details, but you will find calculated calories in `calculatedCalories` property, in case you want to exclude ingredient, send
      ingredient you want to exclude as comma seperated under query param `excludeIngredients`
    * An example for a request
  ```shell
  curl --location 'http://localhost:8080/api/recipes/641644?excludeIngredients=brown%20sugar%2Cvanilla%20essence' \
  --header 'Authorization: Bearer randomtext'
  ```

### Structure

So the idea is to show a structure for this simple project, we got:

* **Client side**: browser or any remote call (Postman for instance)
    * For the browser, we have UI project using react
* **Gateway**: should be responsible about handling requests, includes:
    * Which API is secured and which one is not
    * If API is secured then validate token then pass the request to API
    * It can intercept requests and responses to manage specs like headers or modifying them
* **API**: this is where the actual logic to call Spoonacular APIs

![UML](assets/uml.png)

_**Note**: this might not so accurate, I did it on fly using text tool and GUI tool, I would improve it if this is required by assigment_

### Journey & Challenges

So when I started this project, I could count some challenges that I faced, but I'll keep them in bullets:

* I never worked with React before, this is my first time ever, I decided to YOLO and go to the bleeding edge the latest
* However, for Backend, I worked with Java 8/11 and Spring 4 (not Spring boot) and Play Framework 2.8 before, but I did choose to go with Java 17 and Spring Boot 3.3.x / Spring
  6.1.x
* I like TypeScript more whenever possible, but when I choose a template to start UI, already spent enough time to look for something, so I decided to go with .js and live with it
* Also, the more I work with CoreUI, the more I regret choosing it, I mean I saved a lot of time, but this theme is awful, I would choose some Material UI if I had to choose again
* I tried to stick with Scrum way, so I do have a lot of "better ideas", but maybe out of scoop.

## How to Run

### Prerequisites

* Docker installed, I recommend using [Rancher Desktop](https://rancherdesktop.io/)
* You have Spoonacular account created -> [Sign Up/Log In](https://spoonacular.com/food-api/console#Dashboard)

Docker compose file is ready to load the whole thing, except you need to provide Spoonacular API key to environment variables before running the compose file, so the steps are:

### Running the project

1. Sign In to Spoonacular website, and then go to [console from profile tab](https://spoonacular.com/food-api/console#Profile)
2. "Show API Key" and copy the API key.
3. Set the environment variable:

   **Powershell**:

    ```shell
    $env:SPOONACULAR_API_KEY=<API_KEY>; docker compose up --build
    ```

   **bash/zsh**:
    ```shell
    export SPOONACULAR_API_KEY=<API_KEY> 
    docker-compose up
    ```

   Or any other way you prefer.

4. Once the service started, go to http://localhost:3000/
5. The login page is just "mock" and fake, "hover on "Forgot Password" for a hint

## Run API

For API doc, once you start API, please go to Swagger Page http://localhost:9000/api/swagger-ui/index.html you can change the port to `8080` if you start API standalone if you are
not using docker compose.

**Note**: make sure you "Authorize" first, since currently auth service is not implemented, any random text will work, but header itself is required

![swagger_auth.png](assets/swagger_auth.png)

Or you can run using Postman

```shell
curl --location 'http://localhost:9000/api/recipes?query=tea&pageNo=1&sortBy=calories&sortOrder=asc&excludeIngredients=coffee' \
--header 'Authorization: Bearer randomtext'
```

## Areas to improve

### TODO

Nice to have if there is a time

* **API**:
    * An actual security service, it can be seperated Auth Server or Inside gateway project itself, I have "gateway" just for the sake of showing a structure and making the idea
      more clear
    * In the gateway we need to validate user
    * Some notes added about possible enhancements
    * More tests
* **UI**:
    * If the user is not logged in for example, it should be logged out to log in, and we need a logout logic too
    * Error handler for server side errors
    * Dockerfile to use nginx instead of `vite preview`
    * Better numeric component for min/max calories

### Refactors and Improvements

Some Ideas for cleaner code, not necessary for now as this is Scrum, which is refactoring when needed

* Currently, the service `RecipeServiceImp` is working for Spoonacular, as per requirement, but it would be cleaner if we extract Spoonacular APIs as seperated provider/service
  and `RecipeService` to call it
* Spoonacular query params, URLs and other "magic string" can be converted to enums or constants.

## Credits & Used tools

* [Free React Admin Template](https://coreui.io/product/free-react-admin-template) for UI
* IntelliJ Idea Ultimate 2024 for UI and Backend
* Spring Boot starter wizard for backend (using IDE)
* [PlantUML](https://plantuml.com/) for drawing UML above, the code is added here as a comment

<!-- 
@startuml
Client -> Gateway: Request
activate Gateway

Gateway -> "Auth Service"
activate "Auth Service"
Gateway <- "Auth Service": Validate
deactivate "Auth Service"

Gateway -> "Protected API"
activate "Protected API"

Gateway <-- "Protected API"
deactivate "Protected API"

Gateway -> "Public API":
activate "Public API"
Gateway <-- "Public API"
deactivate "Public API"

Client <-- Gateway: Response
deactivate Gateway
@enduml
-->