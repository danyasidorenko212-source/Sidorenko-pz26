# Запити: книги та відгуки MongoDB

Перед запуском: `docker compose up -d`.

```bash
curl 'http://localhost:8080/api/books/page?page=0&size=5'
curl -i -X POST http://localhost:8080/api/books/1/reviews -H "Content-Type: application/json" -d '{"author":"Олена","rating":5,"text":"Чудова книга"}'
curl 'http://localhost:8080/api/books/1/reviews'
curl -i -X DELETE http://localhost:8080/api/books/1/reviews/65f000000000000000000000
```

Відгуки зберігаються в MongoDB, книги — у PostgreSQL. Перед створенням відгуку сервіс перевіряє, що книга існує.
