-- FR-3: 입장할 때 고르는 세션. 이 마이그레이션 전에 들어온 멤버는 비어 있을 수 있다
alter table member add column session varchar(10)
    check (session in ('VOCAL', 'GUITAR', 'BASS', 'DRUM', 'KEYBOARD', 'ETC'));
