# Hotel Reservation System

A Java client-server application for managing hotel room reservations.

The project uses Java RMI for communication between the console client and the server. It allows users to register, log in, browse hotel rooms, check availability, create reservation requests, view their reservations, and cancel them. The administrator can review pending reservations and either confirm or reject them.

The application is built with Maven and stores data in an H2 database.

## Main Features

- Client registration and login
- Admin login
- Room listing and availability checking
- Reservation request creation
- Reservation cancellation
- Admin reservation approval and rejection
- H2 database storage

## Project Modules

- `hotel-common` - shared models and RMI service interface
- `hotel-server` - server application, database logic, and business logic
- `hotel-client` - console client application

## Documentation

Detailed documentation is available in the [`dokumentacja/`](dokumentacja/) directory:

- [Client documentation](dokumentacja/Dokumentacja-Klient.pdf)
- [Server documentation](dokumentacja/Dokumentacja-Serwer-aktualna.pdf)
