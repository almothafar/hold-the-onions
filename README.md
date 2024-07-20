# YUM Controller

A project to control your dietary habits!

## Introduction

This is an assignment project from Atypon/Wiley, using https://spoonacular.com/food-api/docs API, create a web spring boot application that uses the API from the client side and
appealingly displays recipes.

There should be two main features of this application:

* **Search Recipes**
* **Display information about the recipe**

## How to Run



## Areas to improve

* Currently, the service `RecipeServiceImp` is working for Spoonacular, as per requirement, but it would be cleaner if we extract Spoonacular APIs as seperated provider/service
  and `RecipeService` to call it
* Spoonacular query params, URLs and other "magic string" can be converted to enums or constants.

## Credits & Used tools

* [Free React Admin Template](https://coreui.io/product/free-react-admin-template) for UI
* IntelliJ Idea Ultimate 2024 for UI and Backend
* Spring Boot starter wizard for backend (using IDE)
