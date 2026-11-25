#!/bin/sh
./mvnw versions:display-dependency-updates  -DincludeDirectDependenciesOnly=true -DprocessDependencyManagement=false
./mvnw versions:display-plugin-updates
