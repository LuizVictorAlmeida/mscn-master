# MVP MSCN - Cadastro de Componentes

Aplicação didática com Java 17, Spring Boot, Spring MVC, Thymeleaf, Spring Data JPA e MySQL.

## Funcionalidades
- Cadastrar, listar, pesquisar, editar e excluir componentes.
- Registrar localização física em um único campo (ex.: Setor A / Estante 02 / Gaveta 15).
- Registrar quantidade atual, estoque mínimo e estoque máximo.
- Exibir situação do estoque: abaixo do mínimo, adequado ou acima do máximo.
- Validar campos obrigatórios, código duplicado e mínimo maior que máximo.

## Requisitos
- JDK 17 ou superior
- Maven 3.9+
- MySQL 8+

## Acesso ao Sistema (Login e Perfis)
Ao iniciar a aplicação, o sistema cria automaticamente 3 usuários de demonstração no banco de dados (tabela `usuarios`, com senhas criptografadas via `BCrypt`):

| Usuário | Senha | Perfil | Permissões |
| :--- | :--- | :--- | :--- |
| `admin` | `admin123` | Gestor / Almoxarife (`ADMIN`) | Acesso total (cadastro, edição, exclusão, movimentações, reposição e exportação CSV). |
| `operador` | `operador123` | Operador de Produção (`OPERADOR`) | Visão geral, consulta de catálogo/localização e registro de movimentações (entrada/baixa). |
| `compras` | `compras123` | Compras / Turn-key (`COMPRAS`) | Visão geral, consulta de catálogo (somente leitura), lista de reposição e exportação CSV. |

## Como executar
1. Inicie o MySQL.
2. Execute o arquivo `banco.sql` para criar o banco `mscn_componentes`.
3. Abra `src/main/resources/application.properties` e configure `spring.datasource.username` e `spring.datasource.password`.
4. Na pasta do projeto, execute `mvn spring-boot:run`.
5. Acesse `http://localhost:8080`.

O Hibernate cria a tabela `componentes` automaticamente na primeira execução (`spring.jpa.hibernate.ddl-auto=update`).

## Estrutura para explicar aos alunos
- `model/Componente.java`: representa a entidade/tabela e seus atributos.
- `repository/ComponenteRepository.java`: acesso ao banco usando Spring Data JPA.
- `controller/ComponenteController.java`: recebe as requisições e escolhe as páginas.
- `templates/componentes`: páginas HTML com Thymeleaf.
- `static/css/estilo.css`: aparência das páginas.

## Limites deste MVP
A localização foi modelada como texto único para simplificar a primeira entrega. Em uma próxima versão, pode ser dividida em setor, estante, prateleira e gaveta, com tabelas próprias. Também podem ser adicionados leitura de etiquetas/código de barras, histórico de movimentações, usuários e permissões, importação em lote e alertas automáticos.
