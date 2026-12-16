-- Raspored soba prema urneku (fiksni brojevi 1-87).
-- Kapacitet je broj označenih kreveta: 2 = dvokrevetna, 3 = trokrevetna.
-- Sprat u crtežu: I=1, II=2, III=3, IV=4. Kuhinje i natpisi nisu sobe.
-- Soba nema predodređen spol. Prazna prima oba spola; zauzeta samo spol stanara.

ALTER TABLE soba
    MODIFY tip ENUM('MUSKA','ZENSKA') NULL COMMENT 'ne koristi se; spol određuju stanari';

DELETE s FROM soba s
WHERE s.broj NOT IN (
        '1','2','3','4','5','6','7','8','9','10','11','12','13','14','15','16','17','18',
        '19','20','21','22','23','24','25','26','27','28','29','30','31','32','33','34','35','36',
        '37','38','39','40','41','42','43','44','45','46','47','48','49','50','51','52','53','54',
        '55','56','57','58','59','60','61','62','63','64','65','66','67','68','69','70','71','72',
        '73','74','75','76','77','78','79','80','81','82','83','84','85','86','87'
    )
  AND NOT EXISTS (SELECT 1 FROM smjestaj sm WHERE sm.soba_id = s.id);

INSERT INTO soba (broj, sprat, kapacitet, tip, status) VALUES
    -- I sprat: 1-6 dvokrevetne, 7-18 trokrevetne
    ('1', 1, 2, NULL, 'AKTIVNA'), ('2', 1, 2, NULL, 'AKTIVNA'), ('3', 1, 2, NULL, 'AKTIVNA'),
    ('4', 1, 2, NULL, 'AKTIVNA'), ('5', 1, 2, NULL, 'AKTIVNA'), ('6', 1, 2, NULL, 'AKTIVNA'),
    ('7', 1, 3, NULL, 'AKTIVNA'), ('8', 1, 3, NULL, 'AKTIVNA'), ('9', 1, 3, NULL, 'AKTIVNA'),
    ('10', 1, 3, NULL, 'AKTIVNA'), ('11', 1, 3, NULL, 'AKTIVNA'), ('12', 1, 3, NULL, 'AKTIVNA'),
    ('13', 1, 3, NULL, 'AKTIVNA'), ('14', 1, 3, NULL, 'AKTIVNA'), ('15', 1, 3, NULL, 'AKTIVNA'),
    ('16', 1, 3, NULL, 'AKTIVNA'), ('17', 1, 3, NULL, 'AKTIVNA'), ('18', 1, 3, NULL, 'AKTIVNA'),
    -- II sprat: 19-24 i 31-39 trokrevetne, 25-30 i 40-42 dvokrevetne
    ('19', 2, 3, NULL, 'AKTIVNA'), ('20', 2, 3, NULL, 'AKTIVNA'), ('21', 2, 3, NULL, 'AKTIVNA'),
    ('22', 2, 3, NULL, 'AKTIVNA'), ('23', 2, 3, NULL, 'AKTIVNA'), ('24', 2, 3, NULL, 'AKTIVNA'),
    ('25', 2, 2, NULL, 'AKTIVNA'), ('26', 2, 2, NULL, 'AKTIVNA'), ('27', 2, 2, NULL, 'AKTIVNA'),
    ('28', 2, 2, NULL, 'AKTIVNA'), ('29', 2, 2, NULL, 'AKTIVNA'), ('30', 2, 2, NULL, 'AKTIVNA'),
    ('31', 2, 3, NULL, 'AKTIVNA'), ('32', 2, 3, NULL, 'AKTIVNA'), ('33', 2, 3, NULL, 'AKTIVNA'),
    ('34', 2, 3, NULL, 'AKTIVNA'), ('35', 2, 3, NULL, 'AKTIVNA'), ('36', 2, 3, NULL, 'AKTIVNA'),
    ('37', 2, 3, NULL, 'AKTIVNA'), ('38', 2, 3, NULL, 'AKTIVNA'), ('39', 2, 3, NULL, 'AKTIVNA'),
    ('40', 2, 2, NULL, 'AKTIVNA'), ('41', 2, 2, NULL, 'AKTIVNA'), ('42', 2, 2, NULL, 'AKTIVNA'),
    -- III sprat: 43-48 i 55-63 trokrevetne, 49-54 i 64-66 dvokrevetne
    ('43', 3, 3, NULL, 'AKTIVNA'), ('44', 3, 3, NULL, 'AKTIVNA'), ('45', 3, 3, NULL, 'AKTIVNA'),
    ('46', 3, 3, NULL, 'AKTIVNA'), ('47', 3, 3, NULL, 'AKTIVNA'), ('48', 3, 3, NULL, 'AKTIVNA'),
    ('49', 3, 2, NULL, 'AKTIVNA'), ('50', 3, 2, NULL, 'AKTIVNA'), ('51', 3, 2, NULL, 'AKTIVNA'),
    ('52', 3, 2, NULL, 'AKTIVNA'), ('53', 3, 2, NULL, 'AKTIVNA'), ('54', 3, 2, NULL, 'AKTIVNA'),
    ('55', 3, 3, NULL, 'AKTIVNA'), ('56', 3, 3, NULL, 'AKTIVNA'), ('57', 3, 3, NULL, 'AKTIVNA'),
    ('58', 3, 3, NULL, 'AKTIVNA'), ('59', 3, 3, NULL, 'AKTIVNA'), ('60', 3, 3, NULL, 'AKTIVNA'),
    ('61', 3, 3, NULL, 'AKTIVNA'), ('62', 3, 3, NULL, 'AKTIVNA'), ('63', 3, 3, NULL, 'AKTIVNA'),
    ('64', 3, 2, NULL, 'AKTIVNA'), ('65', 3, 2, NULL, 'AKTIVNA'), ('66', 3, 2, NULL, 'AKTIVNA'),
    -- IV sprat: 67-72 i 79-87 trokrevetne, 73-78 dvokrevetne
    ('67', 4, 3, NULL, 'AKTIVNA'), ('68', 4, 3, NULL, 'AKTIVNA'), ('69', 4, 3, NULL, 'AKTIVNA'),
    ('70', 4, 3, NULL, 'AKTIVNA'), ('71', 4, 3, NULL, 'AKTIVNA'), ('72', 4, 3, NULL, 'AKTIVNA'),
    ('73', 4, 2, NULL, 'AKTIVNA'), ('74', 4, 2, NULL, 'AKTIVNA'), ('75', 4, 2, NULL, 'AKTIVNA'),
    ('76', 4, 2, NULL, 'AKTIVNA'), ('77', 4, 2, NULL, 'AKTIVNA'), ('78', 4, 2, NULL, 'AKTIVNA'),
    ('79', 4, 3, NULL, 'AKTIVNA'), ('80', 4, 3, NULL, 'AKTIVNA'), ('81', 4, 3, NULL, 'AKTIVNA'),
    ('82', 4, 3, NULL, 'AKTIVNA'), ('83', 4, 3, NULL, 'AKTIVNA'), ('84', 4, 3, NULL, 'AKTIVNA'),
    ('85', 4, 3, NULL, 'AKTIVNA'), ('86', 4, 3, NULL, 'AKTIVNA'), ('87', 4, 3, NULL, 'AKTIVNA')
AS nove
ON DUPLICATE KEY UPDATE
    sprat = nove.sprat,
    kapacitet = nove.kapacitet,
    tip = NULL,
    status = 'AKTIVNA';
