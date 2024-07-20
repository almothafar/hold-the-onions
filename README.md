# YUM Controller

A project to control your dietary habits!

## Introduction

This is an assignment project from Atypon/Wiley, using https://spoonacular.com/food-api/docs API, create a web spring boot application that uses the API from the client side and
appealingly displays recipes.

There should be two main features of this application:

* **Search Recipes**
* **Display information about the recipe**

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

4.  Once the service started, go to http://localhost:3000/

## Areas to improve

### TODO

Nice to have if there is a time

* **API**:
    * An actual security service, it can be seperated Auth Server or Inside gateway project itself, I have "gateway" just for the sake of showing a structure and making the idea
      more clear
    * In the gateway we need to validate user
* **UI**:
    * If the user is not logged in for example, it should be logged out to log in, and we need a logout logic too
    * Error handler for server side errors
    * Dockerfile to use nginx instead of `vite preview`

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